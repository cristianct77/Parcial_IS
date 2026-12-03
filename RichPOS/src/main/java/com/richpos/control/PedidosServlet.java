package com.richpos.control;

import com.richpos.logica.Cliente;
import com.richpos.logica.Comanda;
import com.richpos.logica.NovedadEntrega;
import com.richpos.logica.Pedido;
import com.richpos.logica.Producto;
import com.richpos.logica.PromocionPedido;
import com.richpos.logica.Resultado;
import com.richpos.logica.Usuario;
import com.richpos.logica.Validacion;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Interfaz pedidos: Registrar pedido (módulo 01), Generar comanda (módulo 02), Consultar precios vigentes y Aplicar promoción al pedido (módulo 04). */
@WebServlet("/pedidos")
public class PedidosServlet extends InterfazServlet {

    @Override
    protected String interfaz() {
        return "pedidos";
    }

    @Override
    protected void cargar(HttpServletRequest req) throws SQLException {
        req.setAttribute("clientes", Cliente.consultarClientes());
        req.setAttribute("productos", Producto.consultarActivos());
        req.setAttribute("pedidosRegistrados", Pedido.consultarPedidosRegistrados());
        req.setAttribute("recientes", Pedido.consultarRecientes());
        req.setAttribute("novedades", NovedadEntrega.consultarAbiertas());
        Validacion v = new Validacion();
        if (v.validarPermisoConsulta(usuario(req).getIdUsuario())) {
            req.setAttribute("preciosVigentes", Producto.consultarPreciosVigentes());
        }
        req.setAttribute("pedidosModificables", Pedido.consultarPedidosModificables());
    }

    @Override
    protected void ejecutar(String accion, HttpServletRequest req, Usuario u) throws SQLException {
        Validacion v = new Validacion();
        if ("registrarCliente".equals(accion)) {
            String nombre = texto(req, "nombre");
            String telefono = texto(req, "telefono");
            if (!v.validarDatosCliente(nombre, telefono)) {
                error(req, v.getMensaje());
                return;
            }
            Cliente.registrarCliente(nombre, texto(req, "tipoPersona"), telefono, texto(req, "direccion"));
            ok(req, "Cliente registrado.");
        } else if ("registrarPedido".equals(accion)) {
            String[] productos = req.getParameterValues("idProducto");
            String[] pesos = req.getParameterValues("pesoKg");
            List<Pedido.DetallePedido> lineas = new ArrayList<>();
            if (productos != null && pesos != null) {
                for (int i = 0; i < productos.length && i < pesos.length; i++) {
                    if (productos[i] == null || productos[i].isBlank()) {
                        continue;
                    }
                    BigDecimal peso = decimal(pesos[i]);
                    lineas.add(new Pedido.DetallePedido(Integer.parseInt(productos[i]), peso));
                }
            }
            Integer idCliente = entero(req, "idCliente");
            String metodo = texto(req, "metodoEntrega");
            String direccion = texto(req, "direccion");
            String estadoPago = texto(req, "estadoPago");
            String medio = texto(req, "medioPago");
            if (!v.validarDatosPedido(idCliente, metodo, direccion, lineas, estadoPago, medio)) {
                error(req, v.getMensaje());
                return;
            }
            Resultado r = Pedido.registrarPedido(idCliente, u.getIdUsuario(), lineas, metodo, direccion, estadoPago, medio);
            if (r.isExito()) {
                ok(req, r.getMensaje());
            } else {
                error(req, r.getMensaje());
            }
        } else if ("aplicarPromocion".equals(accion)) {
            Integer idPedido = entero(req, "idPedido");
            if (!v.validarSeleccion(idPedido)) {
                error(req, v.getMensaje());
                return;
            }
            String regla = PromocionPedido.verificarPedidoModificable(idPedido);
            if (regla != null) {
                error(req, regla);
                return;
            }
            Resultado r = PromocionPedido.aplicarPromociones(idPedido, u.getIdUsuario());
            if (r.isExito()) {
                ok(req, r.getMensaje());
            } else {
                error(req, r.getMensaje());
            }
        } else if ("generarComanda".equals(accion)) {
            Integer idPedido = entero(req, "idPedido");
            if (!v.validarPedidoParaComanda(idPedido)) {
                error(req, v.getMensaje());
                return;
            }
            Pedido p = Pedido.buscar(idPedido);
            if (p == null || !"Registrado".equals(p.getEstado()) || p.getTotal().signum() <= 0) {
                error(req, "Pedido no válido para comanda.");
                return;
            }
            if (Comanda.verificarComandaActiva(idPedido)) {
                error(req, "El pedido ya tiene una comanda activa.");
                return;
            }
            Comanda c = Comanda.generarComanda(idPedido, u.getIdUsuario());
            ok(req, "Comanda " + c.getConsecutivo() + " generada para el pedido " + Pedido.codigo(idPedido) + ". El pedido pasó a En preparación.");
        }
    }
}
