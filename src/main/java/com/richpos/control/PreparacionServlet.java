package com.richpos.control;

import com.richpos.logica.Comanda;
import com.richpos.logica.Corte;
import com.richpos.logica.MovimientoInventario;
import com.richpos.logica.Paquete;
import com.richpos.logica.Producto;
import com.richpos.logica.Resultado;
import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Interfaz preparación: comandas, presas, calidad, empaque, rótulo y salida de inventario. */
@WebServlet("/preparacion")
public class PreparacionServlet extends InterfazServlet {

    @Override
    protected String interfaz() {
        return "preparacion";
    }

    @Override
    protected void cargar(HttpServletRequest req) throws SQLException {
        req.setAttribute("generadas", Comanda.consultarComandasGeneradas());
        List<Comanda> enPrep = Comanda.consultarEnPreparacion();
        Map<Integer, List<Corte>> cortes = new HashMap<>();
        for (Comanda c : enPrep) {
            cortes.put(c.getIdComanda(), Corte.consultarPorComanda(c.getIdComanda()));
        }
        req.setAttribute("enPreparacion", enPrep);
        req.setAttribute("cortes", cortes);
        req.setAttribute("productos", Producto.consultarActivos());
        req.setAttribute("empacados", Paquete.consultarPaquetesEmpacados());
        req.setAttribute("sinSalida", Paquete.consultarSinSalida());
        Integer rot = entero(req, "rotulo");
        if (rot == null && req.getSession().getAttribute("rotulo") instanceof Integer) {
            rot = (Integer) req.getSession().getAttribute("rotulo");
        }
        if (rot != null) {
            req.setAttribute("paqueteRotulo", Paquete.buscar(rot));
        }
    }

    @Override
    protected void ejecutar(String accion, HttpServletRequest req, Usuario u) throws SQLException {
        Validacion v = new Validacion();
        switch (accion == null ? "" : accion) {
            case "recibirComanda": {
                Integer id = entero(req, "idComanda");
                if (!v.validarDatosComanda(id)) {
                    error(req, v.getMensaje());
                    return;
                }
                if (!"Generada".equals(Comanda.verificarEstadoComanda(id)) || !Comanda.recibirComanda(id, u.getIdUsuario())) {
                    error(req, "La comanda ya fue recibida por otro usuario.");
                    return;
                }
                ok(req, "Comanda recibida: quedó En preparación con responsable " + u.getNombreUsuario() + ".");
                break;
            }
            case "seleccionarPresas": {
                Integer idComanda = entero(req, "idComanda");
                Integer idProducto = entero(req, "idProducto");
                Integer cantidad = entero(req, "cantidad");
                if (!v.validarDatosComanda(idComanda) || !v.validarDatosPresas(idProducto, cantidad)) {
                    error(req, v.getMensaje());
                    return;
                }
                if (!"En preparación".equals(Comanda.verificarEstadoComanda(idComanda))) {
                    error(req, "Solo se seleccionan presas de comandas En preparación.");
                    return;
                }
                if (!Corte.verificarExistencia(idProducto, cantidad)) {
                    error(req, "Existencia insuficiente: disponibles " + Corte.presasDisponibles(idProducto) + " presas.");
                    return;
                }
                List<Corte> l = Corte.seleccionarPresas(idComanda, idProducto, cantidad);
                ok(req, l.size() + " presas registradas en estado Seleccionado.");
                break;
            }
            case "verificarCalidad": {
                Integer idCorte = entero(req, "idCorte");
                BigDecimal temp = decimal(req, "temperatura");
                if (!v.validarDatosCalidad(idCorte, temp)) {
                    error(req, v.getMensaje());
                    return;
                }
                String estado = Corte.verificarCalidadTemperatura(idCorte, temp);
                if (estado == null) {
                    error(req, "El corte no está pendiente de verificación.");
                } else {
                    ok(req, "Verificación guardada: corte " + estado + ".");
                }
                break;
            }
            case "empacar": {
                Integer idPedido = entero(req, "idPedido");
                String tipo = texto(req, "tipoEmpaque");
                if (!v.validarDatosEmpaque(idPedido, tipo)) {
                    error(req, v.getMensaje());
                    return;
                }
                Resultado r = Paquete.empacarSellarProducto(idPedido, tipo);
                if (r.isExito()) {
                    ok(req, r.getMensaje());
                } else {
                    error(req, r.getMensaje());
                }
                break;
            }
            case "rotular": {
                Integer id = entero(req, "idPaquete");
                if (!v.validarDatosPaquete(id)) {
                    error(req, v.getMensaje());
                    return;
                }
                if (!"Empacado".equals(Paquete.verificarEstadoPaquete(id))) {
                    error(req, "El paquete no está listo para rotular.");
                    return;
                }
                String codigo = Paquete.rotularPaquete(id);
                ok(req, "Rótulo " + codigo + " generado.");
                req.getSession().setAttribute("rotulo", id);
                break;
            }
            case "registrarSalida": {
                Integer id = entero(req, "idPaquete");
                if (!v.validarDatosPaquete(id)) {
                    error(req, v.getMensaje());
                    return;
                }
                String regla = MovimientoInventario.verificarSalidaPendiente(id);
                if (regla != null) {
                    error(req, regla);
                    return;
                }
                List<MovimientoInventario> movs = MovimientoInventario.registrarSalida(id, u.getIdUsuario());
                if (movs == null) {
                    error(req, "Stock insuficiente: no se registró la salida.");
                    return;
                }
                StringBuilder sb = new StringBuilder("Salida registrada:");
                for (MovimientoInventario m : movs) {
                    sb.append(' ').append(m.getCodigo()).append(" (").append(m.getNombreProducto()).append(" −").append(m.getCantidadKg()).append(" kg)");
                }
                ok(req, sb.toString());
                break;
            }
            default:
                error(req, "Operación no reconocida.");
        }
    }
}
