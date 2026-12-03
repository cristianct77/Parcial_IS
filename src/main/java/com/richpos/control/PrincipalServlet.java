package com.richpos.control;

import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Interfaz principal: muestra solo las interfaces permitidas para el rol del usuario. */
@WebServlet("/principal")
public class PrincipalServlet extends HttpServlet {

    public static final Map<String, String> INTERFACES = new LinkedHashMap<>();

    static {
        INTERFACES.put("pedidos", "Interfaz pedidos");
        INTERFACES.put("preparacion", "Interfaz preparación");
        INTERFACES.put("domiciliarios", "Interfaz domiciliarios");
        INTERFACES.put("despacho", "Interfaz despacho");
        INTERFACES.put("entrega", "Interfaz entrega");
        INTERFACES.put("abastecimiento", "Interfaz abastecimiento");
        INTERFACES.put("inventario", "Interfaz inventario y finanzas");
        INTERFACES.put("precios", "Interfaz precios");
        INTERFACES.put("caja", "Interfaz caja");
        INTERFACES.put("contabilidad", "Interfaz contabilidad");
        INTERFACES.put("reportes", "Interfaz reportes");
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Usuario u = (Usuario) req.getSession().getAttribute("usuario");
        Map<String, String> permitidas = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : INTERFACES.entrySet()) {
            if (Validacion.puedeVer(u.getRol(), e.getKey())) {
                permitidas.put(e.getKey(), e.getValue());
            }
        }
        req.setAttribute("permitidas", permitidas);
        Object err = req.getSession().getAttribute("error");
        if (err != null) {
            req.setAttribute("error", err);
            req.getSession().removeAttribute("error");
        }
        req.getRequestDispatcher("/WEB-INF/vistas/principal.jsp").forward(req, resp);
    }
}
