package com.richpos.control;

import com.richpos.logica.EstadoResultados;
import com.richpos.logica.ReporteVentas;
import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDate;

/** Interfaz reportes (módulo 05): Generar reporte de ventas, Exportar reporte a Excel o CSV y Calcular utilidad del periodo. */
@WebServlet("/reportes")
public class ReportesServlet extends InterfazServlet {

    @Override
    protected String interfaz() {
        return "reportes";
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (req.getParameter("exportar") == null) {
            super.doGet(req, resp);
            return;
        }
        Usuario u = usuario(req);
        Validacion v = new Validacion();
        Integer idReporte = entero(req, "idReporte");
        String formato = texto(req, "formato");
        if (u == null || !v.verificarAutorizacionUsuario(u.getRol(), interfaz())) {
            resp.sendRedirect(req.getContextPath() + "/principal");
            return;
        }
        if (!v.validarFormato(idReporte, formato)) {
            error(req, v.getMensaje());
            resp.sendRedirect(req.getContextPath() + "/reportes");
            return;
        }
        try {
            String csv = ReporteVentas.exportarReporte(idReporte, formato);
            if (csv == null) {
                error(req, "El reporte no existe.");
                resp.sendRedirect(req.getContextPath() + "/reportes");
                return;
            }
            String nombre = ReporteVentas.buscar(idReporte).getCodigo() + ".csv";
            resp.setContentType("text/csv; charset=UTF-8");
            resp.setHeader("Content-Disposition", "attachment; filename=\"" + nombre + "\"");
            resp.getOutputStream().write(csv.getBytes(StandardCharsets.UTF_8));
        } catch (SQLException e) {
            error(req, "No fue posible consultar la información, intente de nuevo.");
            resp.sendRedirect(req.getContextPath() + "/reportes");
        }
    }

    @Override
    protected void cargar(HttpServletRequest req) throws SQLException {
        LocalDate hoy = LocalDate.now();
        req.setAttribute("hoy", hoy);
        req.setAttribute("inicioMes", hoy.withDayOfMonth(1));
        req.setAttribute("reportes", ReporteVentas.consultarReportesGenerados());
        req.setAttribute("estados", EstadoResultados.consultarRecientes());
        Integer ver = entero(req, "ver");
        Object generado = req.getSession().getAttribute("verReporte");
        if (ver == null && generado != null) {
            ver = (Integer) generado;
        }
        req.getSession().removeAttribute("verReporte");
        if (ver != null) {
            req.setAttribute("reporte", ReporteVentas.buscar(ver));
        }
    }

    @Override
    protected void ejecutar(String accion, HttpServletRequest req, Usuario u) throws SQLException {
        Validacion v = new Validacion();
        if ("generarReporte".equals(accion)) {
            LocalDate desde = fecha(req, "fechaDesde");
            LocalDate hasta = fecha(req, "fechaHasta");
            String canal = texto(req, "canal");
            if (!v.validarParametrosReporte(desde, hasta, canal)) {
                error(req, v.getMensaje());
                return;
            }
            if (!ReporteVentas.verificarVentasPeriodo(desde, hasta, canal)) {
                error(req, "No hay ventas pagadas en el periodo.");
                return;
            }
            ReporteVentas r = ReporteVentas.generarReporte(desde, hasta, canal, u.getIdUsuario());
            ok(req, "Reporte " + r.getCodigo() + " generado: " + r.getNumPedidos() + " pedidos, total neto " + com.richpos.logica.Formato.pesos(r.getTotalNeto()) + ".");
            req.getSession().setAttribute("verReporte", r.getIdReporte());
        } else if ("calcularUtilidad".equals(accion)) {
            LocalDate desde = fecha(req, "fechaDesde");
            LocalDate hasta = fecha(req, "fechaHasta");
            if (!v.validarPeriodo(desde, hasta)) {
                error(req, v.getMensaje());
                return;
            }
            String regla = EstadoResultados.verificarCierresCompletos(desde, hasta);
            if (regla != null) {
                error(req, regla);
                return;
            }
            EstadoResultados e = EstadoResultados.calcularUtilidad(desde, hasta, u.getIdUsuario());
            ok(req, "Utilidad del periodo " + e.getPeriodo() + ": " + com.richpos.logica.Formato.pesos(e.getUtilidadNeta()) + " (margen neto " + com.richpos.logica.Formato.pct(e.getMargenNetoPct()) + ")"
                    + (e.getVentasNetas().signum() == 0 ? ". El periodo no tiene ventas pagadas." : "."));
        }
    }
}
