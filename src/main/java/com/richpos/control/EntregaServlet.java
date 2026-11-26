package com.richpos.control;

import com.richpos.logica.CobroEntrega;
import com.richpos.logica.Domiciliario;
import com.richpos.logica.Entrega;
import com.richpos.logica.NovedadEntrega;
import com.richpos.logica.Resultado;
import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.sql.SQLException;

/** Interfaz entrega (celular del domiciliario). */
@WebServlet("/entrega")
public class EntregaServlet extends InterfazServlet {

    @Override
    protected String interfaz() {
        return "entrega";
    }

    @Override
    protected void cargar(HttpServletRequest req) throws SQLException {
        Usuario u = usuario(req);
        Validacion v = new Validacion();
        if (!v.validarSesionDomiciliario(u.getIdUsuario())) {
            req.setAttribute("error", v.getMensaje());
            return;
        }
        Domiciliario d = Domiciliario.buscarPorUsuario(u.getIdUsuario());
        req.setAttribute("domiciliario", d);
        req.setAttribute("entregas", Entrega.consultarEntregasAsignadas(d.getIdDomiciliario()));
    }

    @Override
    protected void ejecutar(String accion, HttpServletRequest req, Usuario u) throws SQLException {
        Validacion v = new Validacion();
        Domiciliario d = Domiciliario.buscarPorUsuario(u.getIdUsuario());
        Integer idEntrega = entero(req, "idEntrega");
        if (d == null || !v.validarDatosEntrega(idEntrega)) {
            error(req, d == null ? "El usuario no corresponde a un domiciliario registrado." : v.getMensaje());
            return;
        }
        String estado = Entrega.verificarEstadoEntrega(idEntrega, d.getIdDomiciliario());
        if (estado == null) {
            error(req, "La entrega no está asignada a este domiciliario.");
            return;
        }
        switch (accion == null ? "" : accion) {
            case "despacharPedido":
                if (!"Asignada".equals(estado) || !Entrega.despacharPedido(idEntrega)) {
                    error(req, "La entrega no se puede despachar.");
                } else {
                    ok(req, "Entrega " + Entrega.codigo(idEntrega) + " en ruta.");
                }
                break;
            case "entregarPedido": {
                Resultado r = Entrega.entregarPedido(idEntrega);
                if (r.isExito()) {
                    ok(req, r.getMensaje());
                } else {
                    error(req, r.getMensaje());
                }
                break;
            }
            case "registrarCobro": {
                String medio = texto(req, "medioPago");
                BigDecimal valor = decimal(req, "valorRecibido");
                String comprobante = texto(req, "comprobante");
                if (!v.validarDatosCobro(medio, valor, comprobante)) {
                    error(req, v.getMensaje());
                    return;
                }
                String regla = CobroEntrega.verificarSaldo(idEntrega, medio, valor);
                if (regla != null) {
                    error(req, regla);
                    return;
                }
                CobroEntrega c = CobroEntrega.registrarCobro(idEntrega, medio, valor, comprobante);
                ok(req, "Cobro registrado. Cambio a devolver: $" + c.getCambio().toBigInteger());
                break;
            }
            case "registrarNovedad": {
                String tipo = texto(req, "tipo");
                String desc = texto(req, "descripcion");
                if (!v.validarDatosNovedad(tipo, desc)) {
                    error(req, v.getMensaje());
                    return;
                }
                if (!NovedadEntrega.verificarEntregaEnRuta(idEntrega)) {
                    error(req, "Solo se registran novedades sobre entregas en ruta.");
                    return;
                }
                NovedadEntrega.registrarNovedad(idEntrega, tipo, desc);
                ok(req, "Novedad registrada. La entrega quedó Con novedad y el paquete regresa al local.");
                break;
            }
            default:
                error(req, "Operación no reconocida.");
        }
    }
}
