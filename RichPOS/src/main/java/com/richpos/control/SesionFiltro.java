package com.richpos.control;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/** Exige usuario autenticado para todas las interfaces excepto el inicio de sesión y los estilos. */
@WebFilter("/*")
public class SesionFiltro extends HttpFilter {

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain) throws IOException, ServletException {
        req.setCharacterEncoding("UTF-8");
        String ruta = req.getServletPath();
        boolean libre = ruta.equals("/login") || ruta.startsWith("/css/") || ruta.equals("/index.jsp");
        if (!libre && (req.getSession(false) == null || req.getSession(false).getAttribute("usuario") == null)) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        chain.doFilter(req, resp);
    }
}
