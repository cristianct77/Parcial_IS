package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** Mercancía recibida en una entrega del proveedor. */
public class Lote {

    /** Peso registrado de un producto del lote. */
    public static class DetalleLote {
        private int idProducto;
        private String nombreProducto;
        private BigDecimal pesoKg;

        public int getIdProducto() { return idProducto; }
        public String getNombreProducto() { return nombreProducto; }
        public BigDecimal getPesoKg() { return pesoKg; }
    }

    private int idLote;
    private String codigo;
    private int idOrden;
    private int idProveedor;
    private String numeroFactura;
    private LocalDateTime fechaLlegada;
    private BigDecimal temperaturaVehiculo;
    private BigDecimal temperaturaRecepcion;
    private String color;
    private String olor;
    private String estado;
    private String estadoFactura;

    private static Lote mapear(ResultSet rs) throws SQLException {
        Lote l = new Lote();
        l.idLote = rs.getInt("id_lote");
        l.codigo = rs.getString("codigo");
        l.idOrden = rs.getInt("id_orden");
        l.idProveedor = rs.getInt("id_proveedor");
        l.numeroFactura = rs.getString("numero_factura");
        Timestamp t = rs.getTimestamp("fecha_llegada");
        l.fechaLlegada = t == null ? null : t.toLocalDateTime();
        l.temperaturaVehiculo = rs.getBigDecimal("temperatura_vehiculo");
        l.temperaturaRecepcion = rs.getBigDecimal("temperatura_recepcion");
        l.color = rs.getString("color");
        l.olor = rs.getString("olor");
        l.estado = rs.getString("estado");
        l.estadoFactura = rs.getString("estado_factura");
        return l;
    }

    private static final String SELECT = "SELECT l.*, o.id_proveedor, f.estado AS estado_factura FROM lote l JOIN orden_compra o ON o.id_orden = l.id_orden "
            + "LEFT JOIN factura f ON f.id_lote = l.id_lote ";

    /** Regla: solo se reciben órdenes Enviadas o Aprobadas. */
    public static boolean verificarOrdenRecibible(int idOrden) throws SQLException {
        String e = Driver.consultarUno("SELECT estado FROM orden_compra WHERE id_orden = ?", rs -> rs.getString(1), idOrden);
        return "Enviada".equals(e) || "Aprobada".equals(e);
    }

    /** Crea el lote LOT-AAAAMMDD-NN en estado Recibido y deja la orden Recibida. */
    public static Lote recibirLote(int idOrden, String numeroFactura, LocalDateTime fechaLlegada, BigDecimal temperaturaVehiculo, int idUsuario) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            String fecha = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
            int n = Driver.consultarUno(con, "SELECT COUNT(*) FROM lote WHERE codigo LIKE ?", rs -> rs.getInt(1), "LOT-" + fecha + "-%") + 1;
            Lote l = new Lote();
            l.codigo = String.format("LOT-%s-%02d", fecha, n);
            l.idLote = Driver.ejecutar(con, "INSERT INTO lote (codigo, id_orden, id_usuario, numero_factura, fecha_llegada, temperatura_vehiculo, estado) "
                    + "VALUES (?, ?, ?, ?, ?, ?, 'Recibido')", l.codigo, idOrden, idUsuario, numeroFactura.trim(), Timestamp.valueOf(fechaLlegada), temperaturaVehiculo);
            OrdenCompra.actualizarEstado(con, idOrden, "Recibida");
            con.commit();
            l.estado = "Recibido";
            return l;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static boolean verificarEstadoLote(int idLote, String estado) throws SQLException {
        return estado.equals(Driver.consultarUno("SELECT estado FROM lote WHERE id_lote = ?", rs -> rs.getString(1), idLote));
    }

    /** Aceptado si la temperatura está entre 0 y 4 °C, el color es Rosado uniforme y el olor Normal; en otro caso Rechazado. */
    public static String verificarFrescura(int idLote, BigDecimal temperatura, String color, String olor) throws SQLException {
        boolean fresco = temperatura.compareTo(BigDecimal.ZERO) >= 0 && temperatura.compareTo(new BigDecimal("4")) <= 0
                && "Rosado uniforme".equals(color) && "Normal".equals(olor);
        String resultado = fresco ? "Aceptado" : "Rechazado";
        Driver.ejecutar("UPDATE lote SET temperatura_recepcion = ?, color = ?, olor = ?, estado = ? WHERE id_lote = ? AND estado = 'Recibido'",
                temperatura, color, olor, resultado, idLote);
        return resultado;
    }

    /** Guarda el peso de cada producto y deja el lote Pesado. */
    public static boolean registrarPeso(int idLote, Map<Integer, BigDecimal> listaPesos) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            for (Map.Entry<Integer, BigDecimal> e : listaPesos.entrySet()) {
                Driver.ejecutar(con, "INSERT INTO detalle_lote (id_lote, id_producto, peso_kg) VALUES (?, ?, ?)", idLote, e.getKey(), e.getValue());
            }
            Driver.ejecutar(con, "UPDATE lote SET estado = 'Pesado' WHERE id_lote = ?", idLote);
            con.commit();
            return true;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static List<DetalleLote> consultarDetalle(int idLote) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            return consultarDetalle(con, idLote);
        }
    }

    static List<DetalleLote> consultarDetalle(Connection con, int idLote) throws SQLException {
        return Driver.consultar(con, "SELECT d.*, p.nombre FROM detalle_lote d JOIN producto p ON p.id_producto = d.id_producto WHERE d.id_lote = ? ORDER BY p.nombre", rs -> {
            DetalleLote d = new DetalleLote();
            d.idProducto = rs.getInt("id_producto");
            d.nombreProducto = rs.getString("nombre");
            d.pesoKg = rs.getBigDecimal("peso_kg");
            return d;
        }, idLote);
    }

    public static List<Lote> consultarPorEstado(String estado) throws SQLException {
        return Driver.consultar(SELECT + "WHERE l.estado = ? ORDER BY l.fecha_llegada", Lote::mapear, estado);
    }

    /** Lotes pesados cuya factura quedó conciliada y que aún no ingresan al inventario. */
    public static List<Lote> consultarLotesConciliados() throws SQLException {
        return Driver.consultar(SELECT + "WHERE l.estado = 'Pesado' AND f.estado = 'Conciliada' ORDER BY l.fecha_llegada", Lote::mapear);
    }

    /** Lotes pesados que todavía no tienen factura registrada. */
    public static List<Lote> consultarPesadosSinFactura() throws SQLException {
        return Driver.consultar(SELECT + "WHERE l.estado = 'Pesado' AND f.id_factura IS NULL ORDER BY l.fecha_llegada", Lote::mapear);
    }

    public static List<Lote> consultarRecientes() throws SQLException {
        return Driver.consultar(SELECT + "ORDER BY l.id_lote DESC LIMIT 15", Lote::mapear);
    }

    public static Lote buscar(Connection con, int idLote) throws SQLException {
        return Driver.consultarUno(con, SELECT + "WHERE l.id_lote = ?", Lote::mapear, idLote);
    }

    public int getIdLote() { return idLote; }
    public String getCodigo() { return codigo; }
    public int getIdOrden() { return idOrden; }
    public String getCodigoOrden() { return OrdenCompra.codigo(idOrden); }
    public int getIdProveedor() { return idProveedor; }
    public String getNumeroFactura() { return numeroFactura; }
    public LocalDateTime getFechaLlegada() { return fechaLlegada; }
    public BigDecimal getTemperaturaVehiculo() { return temperaturaVehiculo; }
    public BigDecimal getTemperaturaRecepcion() { return temperaturaRecepcion; }
    public String getColor() { return color; }
    public String getOlor() { return olor; }
    public String getEstado() { return estado; }
    public String getEstadoFactura() { return estadoFactura; }
}
