package com.richpos.control;

import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;

/** Base de los controladores de cada interfaz: sesión, autorización, mensajes y lectura de parámetros. */
public abstract class InterfazServlet extends HttpServlet {

    /** Clave de la interfaz usada para la autorización (pedidos, preparacion, ...). */
    protected abstract String interfaz();

    protected abstract void cargar(HttpServletRequest req) throws SQLException;

    protected abstract void ejecutar(String accion, HttpServletRequest req, Usuario u) throws SQLException;

    protected Usuario usuario(HttpServletRequest req) {
        return (Usuario) req.getSession().getAttribute("usuario");
    }

    private boolean autorizado(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Usuario u = usuario(req);
        Validacion v = new Validacion();
        if (u == null || !v.verificarAutorizacionUsuario(u.getRol(), interfaz())) {
            req.getSession().setAttribute("error", "Usuario no autorizado para esta interfaz.");
            resp.sendRedirect(req.getContextPath() + "/principal");
            return false;
        }
        return true;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!autorizado(req, resp)) {
            return;
        }
        try {
            cargar(req);
        } catch (SQLException e) {
            req.setAttribute("error", "No fue posible consultar la información: " + e.getMessage());
        }
        moverMensajes(req);
        req.setAttribute("interfaz", interfaz());
        req.getRequestDispatcher("/WEB-INF/vistas/" + interfaz() + ".jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        if (!autorizado(req, resp)) {
            return;
        }
        try {
            ejecutar(req.getParameter("accion"), req, usuario(req));
        } catch (SQLException e) {
            error(req, "No fue posible guardar, intente de nuevo.");
        }
        String ancla = req.getParameter("volver");
        resp.sendRedirect(req.getContextPath() + "/" + interfaz() + (ancla != null && ancla.matches("[A-Za-z0-9=&_-]+") ? "?" + ancla : ""));
    }

    private void moverMensajes(HttpServletRequest req) {
        for (String k : new String[]{"ok", "error", "rotulo"}) {
            Object m = req.getSession().getAttribute(k);
            if (m != null) {
                req.setAttribute(k, m);
                req.getSession().removeAttribute(k);
            }
        }
    }

    protected void ok(HttpServletRequest req, String m) {
        req.getSession().setAttribute("ok", m);
    }

    protected void error(HttpServletRequest req, String m) {
        req.getSession().setAttribute("error", m);
    }

    protected static Integer entero(HttpServletRequest req, String p) {
        try {
            return Integer.valueOf(req.getParameter(p).trim());
        } catch (Exception e) {
            return null;
        }
    }

    protected static BigDecimal decimal(HttpServletRequest req, String p) {
        return decimal(req.getParameter(p));
    }

    protected static BigDecimal decimal(String s) {
        try {
            return new BigDecimal(s.trim().replace(",", "."));
        } catch (Exception e) {
            return null;
        }
    }

    protected static LocalDateTime fechaHora(HttpServletRequest req, String p) {
        try {
            return LocalDateTime.parse(req.getParameter(p));
        } catch (Exception e) {
            return null;
        }
    }

    protected static java.time.LocalDate fecha(HttpServletRequest req, String p) {
        try {
            return java.time.LocalDate.parse(req.getParameter(p));
        } catch (Exception e) {
            return null;
        }
    }

    protected static String texto(HttpServletRequest req, String p) {
        String s = req.getParameter(p);
        return s == null ? null : s.trim();
    }
}
