package com.richpos.control;

import com.richpos.logica.AlertaStock;
import com.richpos.logica.Factura;
import com.richpos.logica.Lote;
import com.richpos.logica.MovimientoInventario;
import com.richpos.logica.OrdenCompra;
import com.richpos.logica.Producto;
import com.richpos.logica.Rol;
import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Interfaz inventario y finanzas: aprobar orden, contrastar factura, entrada de inventario, stock, mínimo y alertas. */
@WebServlet("/inventario")
public class InventarioServlet extends InterfazServlet {

    @Override
    protected String interfaz() {
        return "inventario";
    }

    @Override
    protected void cargar(HttpServletRequest req) throws SQLException {
        Validacion v = new Validacion();
        String nombre = texto(req, "nombre");
        String estado = texto(req, "estado");
        if (v.validarFiltro(nombre, estado)) {
            req.setAttribute("stock", Producto.consultarStock(nombre, estado));
        } else {
            req.setAttribute("error", v.getMensaje());
        }
        Usuario u = usuario(req);
        if (v.validarPermisoConsulta(u.getIdUsuario(), u.getRol())) {
            req.setAttribute("alertas", AlertaStock.consultarAlertasActivas());
        }
        req.setAttribute("productos", Producto.consultarActivos());
        req.setAttribute("ordenesGeneradas", OrdenCompra.consultarGeneradas());
        List<Lote> sinFactura = Lote.consultarPesadosSinFactura();
        Map<Integer, List<Lote.DetalleLote>> detalles = new HashMap<>();
        for (Lote l : sinFactura) {
            detalles.put(l.getIdLote(), Lote.consultarDetalle(l.getIdLote()));
        }
        req.setAttribute("sinFactura", sinFactura);
        req.setAttribute("detalles", detalles);
        req.setAttribute("conciliados", Lote.consultarLotesConciliados());
        req.setAttribute("lotes", Lote.consultarRecientes());
        Object dif = req.getSession().getAttribute("diferencias");
        if (dif != null) {
            req.setAttribute("diferencias", dif);
            req.getSession().removeAttribute("diferencias");
        }
    }

    @Override
    protected void ejecutar(String accion, HttpServletRequest req, Usuario u) throws SQLException {
        Validacion v = new Validacion();
        switch (accion == null ? "" : accion) {
            case "aprobarOrden": {
                Integer id = entero(req, "idOrden");
                if (id == null || !OrdenCompra.aprobarOrden(id)) {
                    error(req, "Solo se aprueban órdenes en estado Generada.");
                } else {
                    ok(req, "Orden " + OrdenCompra.codigo(id) + " aprobada.");
                }
                break;
            }
            case "contrastarFactura": {
                Integer idLote = entero(req, "idLote");
                String numero = texto(req, "numeroFactura");
                List<Factura.LineaFactura> lineas = new ArrayList<>();
                for (Lote.DetalleLote d : idLote == null ? List.<Lote.DetalleLote>of() : Lote.consultarDetalle(idLote)) {
                    lineas.add(new Factura.LineaFactura(d.getIdProducto(), decimal(req, "kg_" + d.getIdProducto()), decimal(req, "valor_" + d.getIdProducto())));
                }
                if (!v.validarDatosLote(idLote) || !v.validarDatosFactura(numero, lineas)) {
                    error(req, v.getMensaje());
                    return;
                }
                if (!Factura.verificarLotePesado(idLote)) {
                    error(req, "El lote no está pesado o ya tiene factura.");
                    return;
                }
                Factura f = Factura.contrastarFactura(idLote, numero, lineas);
                req.getSession().setAttribute("diferencias", f.getDiferencias());
                if ("Conciliada".equals(f.getEstado())) {
                    ok(req, "Factura Conciliada: todas las diferencias son de máximo 2 %.");
                } else {
                    error(req, "Factura Con diferencias: se requiere nota del proveedor antes del ingreso al inventario.");
                }
                break;
            }
            case "registrarEntrada": {
                Integer idLote = entero(req, "idLote");
                if (!v.validarDatosLote(idLote)) {
                    error(req, v.getMensaje());
                    return;
                }
                if (!MovimientoInventario.verificarFacturaConciliada(idLote)) {
                    error(req, "El lote no tiene factura conciliada o ya ingresó al inventario.");
                    return;
                }
                List<MovimientoInventario> movs = MovimientoInventario.registrarEntrada(idLote, u.getIdUsuario());
                StringBuilder sb = new StringBuilder("Entrada registrada:");
                for (MovimientoInventario m : movs) {
                    sb.append(' ').append(m.getNombreProducto()).append(" +").append(m.getCantidadKg()).append(" kg (saldo ").append(m.getSaldoKg()).append(");");
                }
                ok(req, sb.toString());
                break;
            }
            case "configurarMinimo": {
                if (!Rol.ADMINISTRADOR.equals(u.getRol())) {
                    error(req, "Solo el Administrador puede configurar el stock mínimo.");
                    return;
                }
                Integer idProducto = entero(req, "idProducto");
                BigDecimal minimo = decimal(req, "stockMinimo");
                if (idProducto == null || !v.validarStockMinimo(minimo)) {
                    error(req, idProducto == null ? "Seleccione el producto." : v.getMensaje());
                    return;
                }
                if (!Producto.verificarProductoActivo(idProducto)) {
                    error(req, "El producto está inactivo.");
                    return;
                }
                Producto.configurarStockMinimo(idProducto, minimo);
                ok(req, "Stock mínimo guardado y estado del producto recalculado.");
                break;
            }
            default:
                error(req, "Operación no reconocida.");
        }
    }
}
