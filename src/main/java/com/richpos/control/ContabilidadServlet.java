package com.richpos.control;

import com.richpos.logica.CategoriaGasto;
import com.richpos.logica.Factura;
import com.richpos.logica.GastoOperativo;
import com.richpos.logica.PagoProveedor;
import com.richpos.logica.Proveedor;
import com.richpos.logica.Resultado;
import com.richpos.logica.Rol;
import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Interfaz contabilidad (módulo 05): Registrar gasto operativo, Aprobar gasto, Consultar gastos del periodo,
 * Consultar cuentas por pagar y Registrar pago a proveedor.
 */
@WebServlet("/contabilidad")
public class ContabilidadServlet extends InterfazServlet {

    @Override
    protected String interfaz() {
        return "contabilidad";
    }

    @Override
    protected void cargar(HttpServletRequest req) throws SQLException {
        Validacion v = new Validacion();
        LocalDate hoy = LocalDate.now();
        LocalDate desde = fecha(req, "gDesde") != null ? fecha(req, "gDesde") : hoy.withDayOfMonth(1);
        LocalDate hasta = fecha(req, "gHasta") != null ? fecha(req, "gHasta") : hoy;
        Integer idCategoria = entero(req, "gCategoria");
        req.setAttribute("gDesde", desde);
        req.setAttribute("gHasta", hasta);
        if (v.validarPeriodo(desde, hasta)) {
            List<GastoOperativo> gastos = GastoOperativo.consultarGastos(desde, hasta, idCategoria);
            req.setAttribute("gastos", gastos);
            req.setAttribute("totales", GastoOperativo.totalizarPorCategoria(gastos));
        } else {
            req.setAttribute("error", v.getMensaje());
        }
        Integer idProveedor = entero(req, "proveedor");
        if (v.validarFiltroProveedor(idProveedor)) {
            List<Factura> cuentas = Factura.consultarCuentasPorPagar(idProveedor);
            BigDecimal total = BigDecimal.ZERO;
            for (Factura f : cuentas) {
                total = total.add(f.getSaldo());
            }
            req.setAttribute("cuentas", cuentas);
            req.setAttribute("totalPorPagar", total);
        }
        req.setAttribute("hoy", hoy);
        req.setAttribute("categorias", CategoriaGasto.consultarCategoriasActivas());
        req.setAttribute("pendientes", GastoOperativo.consultarGastosPendientes());
        req.setAttribute("proveedores", Proveedor.consultarProveedores());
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
        if ("registrarGasto".equals(accion)) {
            Integer idCategoria = entero(req, "idCategoria");
            String descripcion = texto(req, "descripcion");
            BigDecimal valor = decimal(req, "valor");
            LocalDate fechaGasto = fecha(req, "fechaGasto");
            String medio = texto(req, "medioPago");
            String soporte = texto(req, "numeroSoporte");
            if (idCategoria == null || !v.validarDatosGasto(descripcion, valor, fechaGasto, medio, soporte)) {
                error(req, idCategoria == null ? "Seleccione la categoría." : v.getMensaje());
                return;
            }
            String regla = GastoOperativo.verificarCajaParaGasto(fechaGasto, medio);
            if (regla != null) {
                error(req, regla);
                return;
            }
            resultado(req, GastoOperativo.registrarGasto(idCategoria, descripcion, valor, fechaGasto, medio, soporte, u.getIdUsuario()));
        } else if ("decidirGasto".equals(accion)) {
            if (!Rol.ADMINISTRADOR.equals(u.getRol())) {
                error(req, "Usuario no autorizado para esta operación.");
                return;
            }
            Integer idGasto = entero(req, "idGasto");
            String decision = texto(req, "decision");
            String motivo = texto(req, "motivo");
            if (!v.validarSeleccion(idGasto) || !v.validarDecision(decision, motivo)) {
                error(req, v.getMensaje());
                return;
            }
            if (!GastoOperativo.verificarGastoPendiente(idGasto)) {
                error(req, "El gasto ya no está pendiente.");
                return;
            }
            resultado(req, GastoOperativo.decidirGasto(idGasto, decision, motivo, u.getIdUsuario()));
        } else if ("registrarPago".equals(accion)) {
            Integer idFactura = entero(req, "idFactura");
            BigDecimal valor = decimal(req, "valor");
            String medio = texto(req, "medioPago");
            String comprobante = texto(req, "comprobante");
            if (idFactura == null || !v.validarDatosPago(valor, medio, comprobante)) {
                error(req, idFactura == null ? "Seleccione la factura." : v.getMensaje());
                return;
            }
            String regla = PagoProveedor.verificarSaldoFactura(idFactura, valor);
            if (regla != null) {
                error(req, regla);
                return;
            }
            resultado(req, PagoProveedor.registrarPago(idFactura, valor, medio, comprobante, u.getIdUsuario()));
        }
    }
}
