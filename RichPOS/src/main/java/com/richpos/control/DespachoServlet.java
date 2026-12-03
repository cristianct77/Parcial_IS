package com.richpos.control;

import com.richpos.logica.Domiciliario;
import com.richpos.logica.Entrega;
import com.richpos.logica.Paquete;
import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.SQLException;

/** Interfaz despacho: Asignar domiciliario. */
@WebServlet("/despacho")
public class DespachoServlet extends InterfazServlet {

    @Override
    protected String interfaz() {
        return "despacho";
    }

    @Override
    protected void cargar(HttpServletRequest req) throws SQLException {
        req.setAttribute("paquetes", Paquete.consultarEnZonaDespacho());
        req.setAttribute("disponibles", Domiciliario.consultarDisponibles());
    }

    @Override
    protected void ejecutar(String accion, HttpServletRequest req, Usuario u) throws SQLException {
        if (!"asignarDomiciliario".equals(accion)) {
            return;
        }
        Validacion v = new Validacion();
        Integer idPaquete = entero(req, "idPaquete");
        Integer idDom = entero(req, "idDomiciliario");
        if (!v.validarDatosAsignacion(idPaquete, idDom)) {
            error(req, v.getMensaje());
            return;
        }
        if (!Entrega.verificarCupoDomiciliario(idDom)) {
            error(req, "Domiciliario sin cupo.");
            return;
        }
        Entrega e = Entrega.asignarDomiciliario(idPaquete, idDom, u.getIdUsuario());
        if (e == null) {
            error(req, "El paquete no está en la zona de despacho.");
            return;
        }
        ok(req, "Entrega " + e.getCodigo() + " asignada a " + Domiciliario.codigo(idDom) + ". El paquete quedó Asignado.");
    }
}
