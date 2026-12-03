package com.richpos.control;

import com.richpos.logica.CajaDiaria;
import com.richpos.logica.Resultado;
import com.richpos.logica.Rol;
import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;

/** Interfaz caja (módulo 05): Abrir caja y Realizar cierre de caja diario. */
@WebServlet("/caja")
public class CajaServlet extends InterfazServlet {

    @Override
    protected String interfaz() {
        return "caja";
    }

    @Override
    protected void cargar(HttpServletRequest req) throws SQLException {
        req.setAttribute("caja", CajaDiaria.consultarResumenCaja(LocalDate.now()));
        req.setAttribute("hoy", LocalDate.now());
    }

    @Override
    protected void ejecutar(String accion, HttpServletRequest req, Usuario u) throws SQLException {
        Validacion v = new Validacion();
        if ("abrirCaja".equals(accion)) {
            if (!Rol.ATENCION.equals(u.getRol()) && !Rol.ADMINISTRADOR.equals(u.getRol())) {
                error(req, "Usuario no autorizado para esta operación.");
                return;
            }
            BigDecimal base = decimal(req, "baseInicial");
            if (!v.validarBaseInicial(base)) {
                error(req, v.getMensaje());
                return;
            }
            String regla = CajaDiaria.verificarCajaSinAbrir(LocalDate.now());
            if (regla != null) {
                error(req, regla);
                return;
            }
            CajaDiaria c = CajaDiaria.abrirCaja(base, u.getIdUsuario());
            ok(req, "Caja del " + c.getFechaTexto() + " abierta a las " + c.getHoraAperturaTexto() + " con base de " + com.richpos.logica.Formato.pesos(base) + ".");
        } else if ("cerrarCaja".equals(accion)) {
            if (!Rol.CONTABILIDAD.equals(u.getRol()) && !Rol.ADMINISTRADOR.equals(u.getRol())) {
                error(req, "Usuario no autorizado para esta operación.");
                return;
            }
            Integer idCaja = entero(req, "idCaja");
            BigDecimal contado = decimal(req, "efectivoContado");
            String observacion = texto(req, "observacion");
            if (!v.validarArqueo(contado, observacion)) {
                error(req, v.getMensaje());
                return;
            }
            if (idCaja == null || !CajaDiaria.verificarCajaAbierta(idCaja)) {
                error(req, "No hay una caja abierta para hoy.");
                return;
            }
            Resultado r = CajaDiaria.cerrarCaja(idCaja, contado, observacion, u.getIdUsuario());
            if (r.isExito()) {
                ok(req, r.getMensaje());
            } else {
                error(req, r.getMensaje());
            }
        }
    }
}
