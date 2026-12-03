package com.richpos.control;

import com.richpos.logica.Domiciliario;
import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.SQLException;

/** Interfaz domiciliarios: Registrar domiciliario. */
@WebServlet("/domiciliarios")
public class DomiciliariosServlet extends InterfazServlet {

    @Override
    protected String interfaz() {
        return "domiciliarios";
    }

    @Override
    protected void cargar(HttpServletRequest req) throws SQLException {
        req.setAttribute("domiciliarios", Domiciliario.consultarTodos());
    }

    @Override
    protected void ejecutar(String accion, HttpServletRequest req, Usuario u) throws SQLException {
        if (!"registrarDomiciliario".equals(accion)) {
            return;
        }
        Validacion v = new Validacion();
        String documento = texto(req, "documento");
        String nombres = texto(req, "nombres");
        String telefono = texto(req, "telefono");
        String vehiculo = texto(req, "tipoVehiculo");
        String placa = texto(req, "placa");
        if (!v.validarDatosDomiciliario(documento, nombres, telefono, vehiculo, placa)) {
            error(req, v.getMensaje());
            return;
        }
        if (!Domiciliario.verificarDocumento(documento)) {
            error(req, "El domiciliario ya existe.");
            return;
        }
        Domiciliario d = new Domiciliario(documento, nombres, telefono, vehiculo, "Moto".equals(vehiculo) ? placa : null);
        Domiciliario.registrarDomiciliario(d);
        ok(req, "Domiciliario " + d.getCodigo() + " registrado en estado Disponible. Usuario: " + documento + " (contraseña inicial: el documento).");
    }
}
