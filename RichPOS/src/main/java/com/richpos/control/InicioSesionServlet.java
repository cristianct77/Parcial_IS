package com.richpos.control;

import com.richpos.logica.Usuario;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;

/** Inicio de sesión. */
@WebServlet(urlPatterns = {"/login", "/salir"})
public class InicioSesionServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (req.getServletPath().equals("/salir")) {
            req.getSession().invalidate();
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        req.getRequestDispatcher("/WEB-INF/vistas/login.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        String nombre = req.getParameter("usuario");
        String contrasena = req.getParameter("contrasena");
        try {
            Usuario u = Usuario.iniciarSesion(nombre == null ? "" : nombre.trim(), contrasena);
            if (u == null) {
                req.setAttribute("error", "Usuario o contraseña incorrectos.");
                req.getRequestDispatcher("/WEB-INF/vistas/login.jsp").forward(req, resp);
                return;
            }
            req.getSession(true).setAttribute("usuario", u);
            resp.sendRedirect(req.getContextPath() + "/principal");
        } catch (SQLException e) {
            req.setAttribute("error", "No fue posible conectar con la base de datos. Revise la configuración en richpos.properties.");
            req.getRequestDispatcher("/WEB-INF/vistas/login.jsp").forward(req, resp);
        }
    }
}
