package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Pedido del cliente (módulo 01) con los cambios de estado de los módulos 02 y 03. */
public class Pedido {

    /** Línea del pedido: producto, peso real y precio vigente al registrar. */
    public static class DetallePedido {
        private int idDetalle;
        private BigDecimal descuento = BigDecimal.ZERO;
        private int idProducto;
        private String nombreProducto;
        private BigDecimal pesoKg;
        private BigDecimal precioKg;
        private BigDecimal subtotal;

        public DetallePedido() {
        }

        public DetallePedido(int idProducto, BigDecimal pesoKg) {
            this.idProducto = idProducto;
            this.pesoKg = pesoKg;
        }

        public int getIdProducto() { return idProducto; }
        public String getNombreProducto() { return nombreProducto; }
        public BigDecimal getPesoKg() { return pesoKg; }
        public BigDecimal getPrecioKg() { return precioKg; }
        public BigDecimal getSubtotal() { return subtotal; }
        public int getIdDetalle() { return idDetalle; }
        public BigDecimal getDescuento() { return descuento; }
    }

    private int idPedido;
    private int idCliente;
    private String nombreCliente;
    private String telefonoCliente;
    private LocalDateTime fecha;
    private BigDecimal total;
    private String estado;
    private String estadoPago;
    private String medioPago;
    private String metodoEntrega;
    private String direccionEntrega;
    private List<DetallePedido> detalle = new ArrayList<>();

    static Pedido mapear(ResultSet rs) throws SQLException {
        Pedido p = new Pedido();
        p.idPedido = rs.getInt("id_pedido");
        p.idCliente = rs.getInt("id_cliente");
        p.nombreCliente = rs.getString("nombre_cliente");
        p.telefonoCliente = rs.getString("telefono_cliente");
        Timestamp t = rs.getTimestamp("fecha");
        p.fecha = t == null ? null : t.toLocalDateTime();
        p.total = rs.getBigDecimal("total");
        p.estado = rs.getString("estado");
        p.estadoPago = rs.getString("estado_pago");
        p.medioPago = rs.getString("medio_pago");
        p.metodoEntrega = rs.getString("metodo_entrega");
        p.direccionEntrega = rs.getString("direccion_entrega");
        return p;
    }

    private static final String SELECT = "SELECT p.*, c.nombre AS nombre_cliente, c.telefono AS telefono_cliente FROM pedido p JOIN cliente c ON c.id_cliente = p.id_cliente ";

    public static String codigo(int idPedido) {
        return String.format("PED-%04d", idPedido);
    }

    public String getCodigo() {
        return codigo(idPedido);
    }

    /**
     * Registra el pedido: verifica la disponibilidad de cada producto, copia el precio vigente,
     * calcula el total y deja el pedido en estado Registrado.
     */
    public static Resultado registrarPedido(int idCliente, int idUsuario, List<DetallePedido> lineas, String metodoEntrega, String direccion,
                                            String estadoPago, String medioPago) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            for (DetallePedido l : lineas) {
                Producto pr = Producto.buscar(con, l.idProducto);
                if (pr == null || !pr.isActivo()) {
                    Driver.revertir(con);
                    return Resultado.error("Producto no disponible.");
                }
                if (pr.getStockActualKg().compareTo(l.pesoKg) < 0) {
                    Driver.revertir(con);
                    return Resultado.error("No hay disponibilidad de " + pr.getNombre() + ": existencia " + pr.getStockActualKg() + " kg.");
                }
                l.precioKg = pr.getPrecioKg();
                l.nombreProducto = pr.getNombre();
            }
            int id = Driver.ejecutar(con, "INSERT INTO pedido (id_cliente, id_usuario, fecha, total, estado, estado_pago, medio_pago, metodo_entrega, direccion_entrega) "
                    + "VALUES (?, ?, NOW(), 0, 'Registrado', ?, ?, ?, ?)", idCliente, idUsuario, estadoPago,
                    "Pagado".equals(estadoPago) ? medioPago : null, metodoEntrega, "Domicilio".equals(metodoEntrega) ? direccion.trim() : null);
            for (DetallePedido l : lineas) {
                Driver.ejecutar(con, "INSERT INTO detalle_pedido (id_pedido, id_producto, peso_kg, precio_kg, subtotal) VALUES (?, ?, ?, ?, ?)",
                        id, l.idProducto, l.pesoKg, l.precioKg, l.pesoKg.multiply(l.precioKg).setScale(2, RoundingMode.HALF_UP));
            }
            BigDecimal total = calcularTotal(con, id);
            con.commit();
            return Resultado.ok("Pedido " + codigo(id) + " registrado. Total: $" + total.setScale(0, RoundingMode.HALF_UP));
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    /** Calcula y guarda el total como la suma de (peso × precio − descuento por promoción) de cada línea. */
    public static BigDecimal calcularTotal(Connection con, int idPedido) throws SQLException {
        BigDecimal total = Driver.consultarUno(con, "SELECT COALESCE(SUM(subtotal - descuento), 0) FROM detalle_pedido WHERE id_pedido = ?", rs -> rs.getBigDecimal(1), idPedido);
        Driver.ejecutar(con, "UPDATE pedido SET total = ? WHERE id_pedido = ?", total, idPedido);
        return total;
    }

    /** Módulo 04: recalcula el total después de aplicar o retirar promociones. */
    public static BigDecimal recalcularTotal(Connection con, int idPedido) throws SQLException {
        return calcularTotal(con, idPedido);
    }

    /** Pedidos registrados, sin comanda y pendientes de pago: los que admiten promociones. */
    public static List<Pedido> consultarPedidosModificables() throws SQLException {
        return Driver.consultar(SELECT + "WHERE p.estado = 'Registrado' AND p.estado_pago = 'Pendiente' AND p.total > 0 "
                + "AND NOT EXISTS (SELECT 1 FROM comanda c WHERE c.id_pedido = p.id_pedido AND c.estado <> 'Anulada') ORDER BY p.fecha", Pedido::mapear);
    }

    public static List<Pedido> consultarPedidosRegistrados() throws SQLException {
        return Driver.consultar(SELECT + "WHERE p.estado = 'Registrado' AND p.total > 0 ORDER BY p.fecha", Pedido::mapear);
    }

    public static List<Pedido> consultarRecientes() throws SQLException {
        return Driver.consultar(SELECT + "ORDER BY p.id_pedido DESC LIMIT 30", Pedido::mapear);
    }

    public static Pedido buscar(Connection con, int idPedido) throws SQLException {
        Pedido p = Driver.consultarUno(con, SELECT + "WHERE p.id_pedido = ?", Pedido::mapear, idPedido);
        if (p != null) {
            p.detalle = Driver.consultar(con, "SELECT d.*, pr.nombre FROM detalle_pedido d JOIN producto pr ON pr.id_producto = d.id_producto WHERE d.id_pedido = ?", rs -> {
                DetallePedido d = new DetallePedido();
                d.idDetalle = rs.getInt("id_detalle");
                d.descuento = rs.getBigDecimal("descuento");
                d.idProducto = rs.getInt("id_producto");
                d.nombreProducto = rs.getString("nombre");
                d.pesoKg = rs.getBigDecimal("peso_kg");
                d.precioKg = rs.getBigDecimal("precio_kg");
                d.subtotal = rs.getBigDecimal("subtotal");
                return d;
            }, idPedido);
        }
        return p;
    }

    public static Pedido buscar(int idPedido) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            return buscar(con, idPedido);
        }
    }

    public static boolean actualizarEstado(Connection con, int idPedido, String estado) throws SQLException {
        return Driver.ejecutar(con, "UPDATE pedido SET estado = ? WHERE id_pedido = ?", estado, idPedido) > 0;
    }

    public static boolean actualizarEstadoPago(Connection con, int idPedido, String estadoPago) throws SQLException {
        return Driver.ejecutar(con, "UPDATE pedido SET estado_pago = ? WHERE id_pedido = ?", estadoPago, idPedido) > 0;
    }

    /** Saldo pendiente: el total si el pedido está pendiente de pago, 0 si está pagado. */
    public static BigDecimal consultarSaldo(Connection con, int idPedido) throws SQLException {
        Pedido p = Driver.consultarUno(con, SELECT + "WHERE p.id_pedido = ?", Pedido::mapear, idPedido);
        return p == null || "Pagado".equals(p.estadoPago) ? BigDecimal.ZERO : p.total;
    }

    public int getIdPedido() { return idPedido; }
    public int getIdCliente() { return idCliente; }
    public String getNombreCliente() { return nombreCliente; }
    public String getTelefonoCliente() { return telefonoCliente; }
    public LocalDateTime getFecha() { return fecha; }
    public BigDecimal getTotal() { return total; }
    public String getEstado() { return estado; }
    public String getEstadoPago() { return estadoPago; }
    public String getMedioPago() { return medioPago; }
    public String getMetodoEntrega() { return metodoEntrega; }
    public String getDireccionEntrega() { return direccionEntrega; }
    public List<DetallePedido> getDetalle() { return detalle; }
}
