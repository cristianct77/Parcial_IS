package com.richpos.control;

import com.richpos.logica.ListaPrecios;
import com.richpos.logica.MovimientoInventario;
import com.richpos.logica.PrecioProducto;
import com.richpos.logica.Producto;
import com.richpos.logica.Promocion;
import com.richpos.logica.Resultado;
import com.richpos.logica.Rol;
import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;

/**
 * Interfaz precios (módulo 04): Consultar costo por kilo, Configurar margen mínimo, Registrar precio por kilo, Actualizar precio vigente,
 * Consultar historial de precios, Crear promoción, Aprobar promoción y Publicar lista de precios.
 */
@WebServlet("/precios")
public class PreciosServlet extends InterfazServlet {

    @Override
    protected String interfaz() {
        return "precios";
    }

    @Override
    protected void cargar(HttpServletRequest req) throws SQLException {
        Validacion v = new Validacion();
        LocalDate hasta = fecha(req, "costoHasta") != null ? fecha(req, "costoHasta") : LocalDate.now();
        LocalDate desde = fecha(req, "costoDesde") != null ? fecha(req, "costoDesde") : hasta.minusDays(29);
        req.setAttribute("costoDesde", desde);
        req.setAttribute("costoHasta", hasta);
        if (v.validarPeriodo(desde, hasta, 90)) {
            req.setAttribute("costos", MovimientoInventario.consultarCostoPorKilo(desde, hasta));
        } else {
            req.setAttribute("error", v.getMensaje());
        }
        Integer idProducto = entero(req, "histProducto");
        if (idProducto != null) {
            LocalDate hd = fecha(req, "histDesde");
            LocalDate hh = fecha(req, "histHasta");
            if (v.validarFiltroHistorial(idProducto, hd, hh)) {
                req.setAttribute("historial", PrecioProducto.consultarHistorial(idProducto, hd, hh));
            } else {
                req.setAttribute("error", v.getMensaje());
            }
        }
        req.setAttribute("hoy", LocalDate.now());
        req.setAttribute("productos", Producto.consultarActivos());
        req.setAttribute("programados", PrecioProducto.consultarPreciosProgramados());
        req.setAttribute("pendientes", Promocion.consultarPromocionesPendientes());
        req.setAttribute("promociones", Promocion.consultarRecientes());
        req.setAttribute("vistaPrevia", ListaPrecios.generarVistaPrevia());
        req.setAttribute("listaPublicada", ListaPrecios.consultarListaPublicada());
    }

    private boolean soloRol(HttpServletRequest req, Usuario u, String rol) {
        if (!rol.equals(u.getRol())) {
            error(req, "Usuario no autorizado para esta operación.");
            return false;
        }
        return true;
    }

    private void resultado(HttpServletRequest req, Resultado r) {
        if (r.isExito()) {
            ok(req, r.getMensaje());
        } else {
            error(req, r.getMensaje());
        }
    }

    @Override
    protected void ejecutar(String accion, HttpServletRequest req, Usuario u) throws SQLException {
        Validacion v = new Validacion();
        if ("configurarMargen".equals(accion)) {
            if (!soloRol(req, u, Rol.ADMINISTRADOR)) {
                return;
            }
            Integer idProducto = entero(req, "idProducto");
            BigDecimal margen = decimal(req, "margenMinimo");
            if (idProducto == null || !v.validarMargenMinimo(margen)) {
                error(req, idProducto == null ? "Seleccione el producto." : v.getMensaje());
                return;
            }
            if (!Producto.verificarProductoActivo(idProducto)) {
                error(req, "El producto no está activo.");
                return;
            }
            Producto.configurarMargenMinimo(idProducto, margen);
            ok(req, "Margen mínimo guardado: " + com.richpos.logica.Formato.pct(margen) + ".");
        } else if ("registrarPrecio".equals(accion)) {
            if (!soloRol(req, u, Rol.ADMINISTRADOR)) {
                return;
            }
            Integer idProducto = entero(req, "idProducto");
            BigDecimal precio = decimal(req, "precioKg");
            LocalDate inicio = fecha(req, "fechaInicio");
            if (idProducto == null || !v.validarDatosPrecio(precio, inicio)) {
                error(req, idProducto == null ? "Seleccione el producto." : v.getMensaje());
                return;
            }
            String regla = PrecioProducto.verificarMargenPrecio(idProducto, precio);
            if (regla != null) {
                error(req, regla);
                return;
            }
            resultado(req, PrecioProducto.registrarPrecio(idProducto, precio, inicio, u.getIdUsuario()));
        } else if ("actualizarVigente".equals(accion)) {
            if (!soloRol(req, u, Rol.ADMINISTRADOR)) {
                return;
            }
            Integer idPrecio = entero(req, "idPrecio");
            if (!v.validarSeleccion(idPrecio)) {
                error(req, v.getMensaje());
                return;
            }
            String regla = PrecioProducto.verificarFechaInicio(idPrecio);
            if (regla != null) {
                error(req, regla);
                return;
            }
            resultado(req, PrecioProducto.actualizarPrecioVigente(idPrecio));
        } else if ("crearPromocion".equals(accion)) {
            if (!soloRol(req, u, Rol.ADMINISTRADOR)) {
                return;
            }
            Integer idProducto = entero(req, "idProducto");
            String tipo = texto(req, "tipo");
            BigDecimal valor = decimal(req, "valor");
            BigDecimal pesoMinimo = decimal(req, "pesoMinimo");
            LocalDate inicio = fecha(req, "fechaInicio");
            LocalDate fin = fecha(req, "fechaFin");
            if (idProducto == null || !v.validarDatosPromocion(tipo, valor, pesoMinimo, inicio, fin)) {
                error(req, idProducto == null ? "Seleccione el producto." : v.getMensaje());
                return;
            }
            String regla = Promocion.verificarCruceVigencia(idProducto, inicio, fin);
            if (regla != null) {
                error(req, regla);
                return;
            }
            resultado(req, Promocion.crearPromocion(texto(req, "nombre"), idProducto, tipo, valor, pesoMinimo, inicio, fin, u.getIdUsuario()));
        } else if ("decidirPromocion".equals(accion)) {
            if (!soloRol(req, u, Rol.CONTABILIDAD)) {
                return;
            }
            Integer idPromocion = entero(req, "idPromocion");
            String decision = texto(req, "decision");
            String motivo = texto(req, "motivo");
            if (!v.validarSeleccion(idPromocion) || !v.validarDecision(decision, motivo)) {
                error(req, v.getMensaje());
                return;
            }
            String regla = Promocion.verificarMargenPromocion(idPromocion, decision);
            if (regla != null) {
                error(req, regla);
                return;
            }
            resultado(req, Promocion.decidirPromocion(idPromocion, decision, motivo, u.getIdUsuario()));
        } else if ("publicarLista".equals(accion)) {
            if (!soloRol(req, u, Rol.ADMINISTRADOR)) {
                return;
            }
            String observacion = texto(req, "observacion");
            if (!v.validarDatosLista(observacion)) {
                error(req, v.getMensaje());
                return;
            }
            String regla = ListaPrecios.verificarPreciosVigentes();
            if (regla != null) {
                error(req, regla);
                return;
            }
            ListaPrecios l = ListaPrecios.publicarLista(observacion, u.getIdUsuario());
            ok(req, "Lista " + l.getCodigo() + " publicada con " + l.getDetalle().size() + " productos. La lista anterior quedó Reemplazada.");
        }
    }
}
