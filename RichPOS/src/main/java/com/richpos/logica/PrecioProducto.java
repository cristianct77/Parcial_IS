package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Precio por kilo de un producto con su vigencia (módulo 04). Estados: Programado, Vigente, Histórico, Anulado. */
public class PrecioProducto {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private int idPrecio;
    private int idProducto;
    private String nombreProducto;
    private String nombreUsuario;
    private BigDecimal precioKg;
    private BigDecimal costoRefKg;
    private BigDecimal margenPct;
    private LocalDate fechaInicio;
    private LocalDateTime fechaFin;
    private LocalDateTime fechaRegistro;
    private String estado;
    private BigDecimal variacionPct;

    static PrecioProducto mapear(ResultSet rs) throws SQLException {
        PrecioProducto p = new PrecioProducto();
        p.idPrecio = rs.getInt("id_precio");
        p.idProducto = rs.getInt("id_producto");
        p.nombreProducto = rs.getString("nombre_producto");
        p.nombreUsuario = rs.getString("nombre_usuario");
        p.precioKg = rs.getBigDecimal("precio_kg");
        p.costoRefKg = rs.getBigDecimal("costo_ref_kg");
        p.margenPct = rs.getBigDecimal("margen_pct");
        p.fechaInicio = rs.getDate("fecha_inicio").toLocalDate();
        Timestamp f = rs.getTimestamp("fecha_fin");
        p.fechaFin = f == null ? null : f.toLocalDateTime();
        p.fechaRegistro = rs.getTimestamp("fecha_registro").toLocalDateTime();
        p.estado = rs.getString("estado");
        return p;
    }

    private static final String SELECT = "SELECT pp.*, pr.nombre AS nombre_producto, u.nombre_usuario FROM precio_producto pp "
            + "JOIN producto pr ON pr.id_producto = pp.id_producto JOIN usuario u ON u.id_usuario = pp.id_usuario ";

    public static String codigo(int idPrecio) {
        return String.format("PRE-%04d", idPrecio);
    }

    /** Margen sobre el costo con un decimal: (precio − costo) ÷ costo × 100. */
    public static BigDecimal calcularMargen(BigDecimal precio, BigDecimal costo) {
        if (costo == null || costo.signum() == 0) {
            return null;
        }
        return precio.subtract(costo).multiply(new BigDecimal("100")).divide(costo, 1, RoundingMode.HALF_UP);
    }

    /** Regla de HU-57: el margen frente al último costo debe ser mayor o igual al mínimo. Retorna el mensaje de error o null si cumple. */
    public static String verificarMargenPrecio(int idProducto, BigDecimal precioKg) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            Producto p = Producto.buscar(con, idProducto);
            if (p == null || !p.isActivo()) {
                return "El producto no está activo.";
            }
            BigDecimal margen = calcularMargen(precioKg, MovimientoInventario.consultarUltimoCosto(con, idProducto));
            if (margen != null && margen.compareTo(p.getMargenMinimoPct()) < 0) {
                return "El precio deja un margen de " + Formato.pct(margen) + ", menor al mínimo de " + Formato.pct(p.getMargenMinimoPct()) + ".";
            }
            return null;
        }
    }

    /** Guarda el precio en estado Programado con el costo de referencia; un precio Programado anterior del producto queda Anulado. */
    public static Resultado registrarPrecio(int idProducto, BigDecimal precioKg, LocalDate fechaInicio, int idUsuario) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            BigDecimal costo = MovimientoInventario.consultarUltimoCosto(con, idProducto);
            BigDecimal margen = calcularMargen(precioKg, costo);
            Driver.ejecutar(con, "UPDATE precio_producto SET estado = 'Anulado' WHERE id_producto = ? AND estado = 'Programado'", idProducto);
            int id = Driver.ejecutar(con, "INSERT INTO precio_producto (id_producto, id_usuario, precio_kg, costo_ref_kg, margen_pct, fecha_inicio, fecha_registro, estado) "
                    + "VALUES (?, ?, ?, ?, ?, ?, NOW(), 'Programado')", idProducto, idUsuario, precioKg, costo, margen, fechaInicio);
            con.commit();
            String m = "Precio " + codigo(id) + " programado: " + Formato.pesos(precioKg) + "/kg desde " + fechaInicio.format(DMY);
            return Resultado.ok(costo == null ? m + ". El producto no tiene costo registrado: se guardó sin costo de referencia."
                    : m + "; margen " + Formato.pct(margen) + " sobre el costo de " + Formato.pesos(costo) + ".");
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static List<PrecioProducto> consultarPreciosProgramados() throws SQLException {
        return Driver.consultar(SELECT + "WHERE pp.estado = 'Programado' ORDER BY pp.fecha_inicio, pr.nombre", PrecioProducto::mapear);
    }

    /** Regla de HU-58: precio Programado con fecha de inicio cumplida. Retorna el mensaje de error o null si cumple. */
    public static String verificarFechaInicio(int idPrecio) throws SQLException {
        PrecioProducto p = Driver.consultarUno(SELECT + "WHERE pp.id_precio = ?", PrecioProducto::mapear, idPrecio);
        if (p == null || !"Programado".equals(p.estado)) {
            return "El precio seleccionado no está programado.";
        }
        if (p.fechaInicio.isAfter(LocalDate.now())) {
            return "El precio aún no está vigente; se puede actualizar desde el " + p.fechaInicio.format(DMY) + ".";
        }
        return null;
    }

    /** Cierra el precio vigente anterior (Histórico), deja vigente el programado y actualiza el precio del producto en una transacción. */
    public static Resultado actualizarPrecioVigente(int idPrecio) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            PrecioProducto p = Driver.consultarUno(con, SELECT + "WHERE pp.id_precio = ? AND pp.estado = 'Programado' FOR UPDATE", PrecioProducto::mapear, idPrecio);
            if (p == null) {
                Driver.revertir(con);
                return Resultado.error("El precio seleccionado no está programado.");
            }
            Driver.ejecutar(con, "UPDATE precio_producto SET estado = 'Histórico', fecha_fin = NOW() WHERE id_producto = ? AND estado = 'Vigente'", p.idProducto);
            Driver.ejecutar(con, "UPDATE precio_producto SET estado = 'Vigente' WHERE id_precio = ?", idPrecio);
            Producto.actualizarPrecio(con, p.idProducto, p.precioKg);
            con.commit();
            return Resultado.ok("Precio vigente de " + p.nombreProducto + ": " + Formato.pesos(p.precioKg) + "/kg. El precio anterior quedó en el historial.");
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    /** Precios del producto que estuvieron vigentes en el rango (más el programado), del más reciente al más antiguo, con su variación. */
    public static List<PrecioProducto> consultarHistorial(int idProducto, LocalDate fechaDesde, LocalDate fechaHasta) throws SQLException {
        List<PrecioProducto> l = Driver.consultar(SELECT + "WHERE pp.id_producto = ? AND pp.estado <> 'Anulado' AND pp.fecha_inicio <= ? "
                + "AND (pp.fecha_fin IS NULL OR DATE(pp.fecha_fin) >= ?) ORDER BY pp.fecha_inicio DESC, pp.id_precio DESC", PrecioProducto::mapear,
                idProducto, fechaHasta, fechaDesde);
        for (int i = 0; i < l.size() - 1; i++) {
            BigDecimal anterior = l.get(i + 1).precioKg;
            l.get(i).variacionPct = l.get(i).precioKg.subtract(anterior).multiply(new BigDecimal("100")).divide(anterior, 1, RoundingMode.HALF_UP);
        }
        return l;
    }

    public String getCodigo() { return codigo(idPrecio); }
    public int getIdPrecio() { return idPrecio; }
    public int getIdProducto() { return idProducto; }
    public String getNombreProducto() { return nombreProducto; }
    public String getNombreUsuario() { return nombreUsuario; }
    public BigDecimal getPrecioKg() { return precioKg; }
    public BigDecimal getCostoRefKg() { return costoRefKg; }
    public BigDecimal getMargenPct() { return margenPct; }
    public LocalDate getFechaInicio() { return fechaInicio; }
    public String getFechaInicioTexto() { return fechaInicio.format(DMY); }
    public LocalDateTime getFechaFin() { return fechaFin; }
    public String getFechaFinTexto() { return fechaFin == null ? "" : fechaFin.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")); }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }
    public String getEstado() { return estado; }
    public BigDecimal getVariacionPct() { return variacionPct; }
}
