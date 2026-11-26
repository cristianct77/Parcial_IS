package com.richpos.control;

import com.richpos.logica.Lote;
import com.richpos.logica.Merma;
import com.richpos.logica.OrdenCompra;
import com.richpos.logica.Producto;
import com.richpos.logica.Proveedor;
import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** Interfaz abastecimiento: orden de compra, recepción del lote, frescura, pesaje y mermas. */
@WebServlet("/abastecimiento")
public class AbastecimientoServlet extends InterfazServlet {

    @Override
    protected String interfaz() {
        return "abastecimiento";
    }

    @Override
    protected void cargar(HttpServletRequest req) throws SQLException {
        req.setAttribute("proveedores", Proveedor.consultarProveedores());
        req.setAttribute("ordenes", OrdenCompra.consultarRecientes());
        req.setAttribute("porRecibir", OrdenCompra.consultarOrdenesPorRecibir());
        req.setAttribute("recibidos", Lote.consultarPorEstado("Recibido"));
        req.setAttribute("aceptados", Lote.consultarPorEstado("Aceptado"));
        req.setAttribute("lotes", Lote.consultarRecientes());
        req.setAttribute("productos", Producto.consultarActivos());
        req.setAttribute("mermas", Merma.consultarRecientes());
    }

    @Override
    protected void ejecutar(String accion, HttpServletRequest req, Usuario u) throws SQLException {
        Validacion v = new Validacion();
        switch (accion == null ? "" : accion) {
            case "generarOrden": {
                Integer idProv = entero(req, "idProveedor");
                BigDecimal valor = decimal(req, "valorTotal");
                if (!v.validarDatosOrden(idProv, valor)) {
                    error(req, v.getMensaje());
                    return;
                }
                int id = OrdenCompra.generarOrden(idProv, valor);
                ok(req, "Orden " + OrdenCompra.codigo(id) + " generada.");
                break;
            }
            case "recibirLote": {
                Integer idOrden = entero(req, "idOrden");
                String factura = texto(req, "numeroFactura");
                LocalDateTime llegada = fechaHora(req, "fechaLlegada");
                BigDecimal tempVeh = decimal(req, "temperaturaVehiculo");
                if (!v.validarDatosLote(idOrden, factura, llegada)) {
                    error(req, v.getMensaje());
                    return;
                }
                if (tempVeh == null) {
                    error(req, "Digite la temperatura del vehículo.");
                    return;
                }
                if (!Lote.verificarOrdenRecibible(idOrden)) {
                    error(req, "La orden no está lista para recibir.");
                    return;
                }
                Lote l = Lote.recibirLote(idOrden, factura, llegada, tempVeh, u.getIdUsuario());
                ok(req, "Lote " + l.getCodigo() + " recibido. La orden " + OrdenCompra.codigo(idOrden) + " quedó Recibida.");
                break;
            }
            case "verificarFrescura": {
                Integer idLote = entero(req, "idLote");
                BigDecimal temp = decimal(req, "temperatura");
                String color = texto(req, "color");
                String olor = texto(req, "olor");
                if (!v.validarDatosLote(idLote) || !v.validarDatosFrescura(temp, color, olor)) {
                    error(req, v.getMensaje());
                    return;
                }
                if (!Lote.verificarEstadoLote(idLote, "Recibido")) {
                    error(req, "El lote no está en estado Recibido.");
                    return;
                }
                ok(req, "Resultado de la verificación: lote " + Lote.verificarFrescura(idLote, temp, color, olor) + ".");
                break;
            }
            case "pesarMercancia": {
                Integer idLote = entero(req, "idLote");
                Map<Integer, BigDecimal> pesos = new LinkedHashMap<>();
                for (Map.Entry<String, String[]> e : req.getParameterMap().entrySet()) {
                    if (e.getKey().startsWith("peso_") && e.getValue().length > 0 && !e.getValue()[0].isBlank()) {
                        pesos.put(Integer.valueOf(e.getKey().substring(5)), decimal(e.getValue()[0]));
                    }
                }
                if (!v.validarDatosLote(idLote) || !v.validarPesos(pesos)) {
                    error(req, v.getMensaje());
                    return;
                }
                if (!Lote.verificarEstadoLote(idLote, "Aceptado")) {
                    error(req, "El lote no está aceptado: no se permite pesar.");
                    return;
                }
                Lote.registrarPeso(idLote, pesos);
                ok(req, "Pesos registrados. El lote quedó Pesado.");
                break;
            }
            case "registrarMerma": {
                Integer idProducto = entero(req, "idProducto");
                Integer idLote = entero(req, "idLote");
                BigDecimal peso = decimal(req, "pesoKg");
                String motivo = texto(req, "motivo");
                String desc = texto(req, "descripcion");
                if (idProducto == null) {
                    error(req, "Seleccione el producto.");
                    return;
                }
                if (!v.validarDatosMerma(peso, motivo, desc)) {
                    error(req, v.getMensaje());
                    return;
                }
                if (!Merma.verificarStockDisponible(idProducto, peso)) {
                    error(req, "El peso de la merma supera el stock disponible.");
                    return;
                }
                Merma m = Merma.registrarMerma(idProducto, idLote, peso, motivo, desc, u.getIdUsuario());
                if (m == null) {
                    error(req, "Stock insuficiente: no se registró la merma.");
                } else if ("Pendiente".equals(m.getEstado())) {
                    ok(req, "Merma registrada en estado Pendiente: supera 5 kg y requiere aprobación del administrador. El stock no cambia.");
                } else {
                    ok(req, "Merma registrada y descontada del inventario.");
                }
                break;
            }
            default:
                error(req, "Operación no reconocida.");
        }
    }
}
