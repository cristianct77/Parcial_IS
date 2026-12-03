package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Producto del inventario (stock en kilogramos). */
public class Producto {

    private int idProducto;
    private String nombre;
    private BigDecimal precioKg;
    private BigDecimal stockActualKg;
    private BigDecimal stockMinimoKg;
    private LocalDateTime fechaUltimoMov;
    private boolean activo;
    private BigDecimal margenMinimoPct;
    private java.time.LocalDate fechaVigencia;
    private Promocion promocion;

    static Producto mapear(ResultSet rs) throws SQLException {
        Producto p = new Producto();
        p.idProducto = rs.getInt("id_producto");
        p.nombre = rs.getString("nombre");
        p.precioKg = rs.getBigDecimal("precio_kg");
        p.stockActualKg = rs.getBigDecimal("stock_actual_kg");
        p.stockMinimoKg = rs.getBigDecimal("stock_minimo_kg");
        Timestamp t = rs.getTimestamp("fecha_ultimo_mov");
        p.fechaUltimoMov = t == null ? null : t.toLocalDateTime();
        p.activo = rs.getBoolean("activo");
        p.margenMinimoPct = rs.getBigDecimal("margen_minimo_pct");
        return p;
    }

    public static List<Producto> consultarActivos() throws SQLException {
        return Driver.consultar("SELECT * FROM producto WHERE activo = 1 ORDER BY nombre", Producto::mapear);
    }

    public static Producto buscar(Connection con, int idProducto) throws SQLException {
        return Driver.consultarUno(con, "SELECT * FROM producto WHERE id_producto = ?", Producto::mapear, idProducto);
    }

    /** Módulo 01: verifica que haya existencia para el peso solicitado. */
    public static boolean verificarDisponibilidad(int idProducto, BigDecimal pesoKg) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            Producto p = buscar(con, idProducto);
            return p != null && p.activo && p.stockActualKg.compareTo(pesoKg) >= 0;
        }
    }

    /**
     * Suma (cantidadKg positiva) o descuenta (negativa) stock dentro de la transacción recibida.
     * Retorna el nuevo saldo, o null si el stock quedaría negativo.
     */
    public static BigDecimal actualizarStock(Connection con, int idProducto, BigDecimal cantidadKg) throws SQLException {
        Producto p = Driver.consultarUno(con, "SELECT * FROM producto WHERE id_producto = ? FOR UPDATE", Producto::mapear, idProducto);
        if (p == null) {
            return null;
        }
        BigDecimal saldo = p.stockActualKg.add(cantidadKg);
        if (saldo.signum() < 0) {
            return null;
        }
        Driver.ejecutar(con, "UPDATE producto SET stock_actual_kg = ?, fecha_ultimo_mov = NOW() WHERE id_producto = ?", saldo, idProducto);
        return saldo;
    }

    /** Consulta de stock con filtros por nombre y por estado (Normal, Bajo, Agotado). */
    public static List<Producto> consultarStock(String nombre, String estado) throws SQLException {
        List<Producto> todos = Driver.consultar("SELECT * FROM producto WHERE activo = 1 AND nombre LIKE ? ORDER BY nombre", Producto::mapear,
                "%" + (nombre == null ? "" : nombre.trim()) + "%");
        if (estado == null || estado.isEmpty() || "Todos".equals(estado)) {
            return todos;
        }
        List<Producto> r = new ArrayList<>();
        for (Producto p : todos) {
            if (estado.equals(p.calcularEstadoStock())) {
                r.add(p);
            }
        }
        return r;
    }

    public static boolean verificarProductoActivo(int idProducto) throws SQLException {
        Boolean a = Driver.consultarUno("SELECT activo FROM producto WHERE id_producto = ?", rs -> rs.getBoolean(1), idProducto);
        return a != null && a;
    }

    /** Guarda el nuevo stock mínimo y evalúa la alerta en la misma transacción. */
    public static boolean configurarStockMinimo(int idProducto, BigDecimal stockMinimoKg) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            Driver.ejecutar(con, "UPDATE producto SET stock_minimo_kg = ? WHERE id_producto = ?", stockMinimoKg, idProducto);
            AlertaStock.evaluarAlerta(con, idProducto);
            con.commit();
            return true;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    // ------------------------------------------------------------------ módulo 04
    /** Guarda el margen mínimo (porcentaje sobre el costo) del producto. */
    public static boolean configurarMargenMinimo(int idProducto, BigDecimal margenMinimoPct) throws SQLException {
        return Driver.ejecutar("UPDATE producto SET margen_minimo_pct = ? WHERE id_producto = ? AND activo = 1", margenMinimoPct, idProducto) > 0;
    }

    /** Copia el precio vigente en el producto (redundancia controlada que usa el registro de pedidos). */
    public static boolean actualizarPrecio(Connection con, int idProducto, BigDecimal precioKg) throws SQLException {
        return Driver.ejecutar(con, "UPDATE producto SET precio_kg = ? WHERE id_producto = ?", precioKg, idProducto) > 0;
    }

    /** Productos activos con su precio vigente, la fecha desde la que aplica y la promoción activa, si existe. */
    public static List<Producto> consultarPreciosVigentes() throws SQLException {
        Promocion.actualizarEstadosVigencia();
        try (Connection con = Driver.solicitarConexion()) {
            List<Producto> lista = Driver.consultar(con, "SELECT p.*, (SELECT pp.fecha_inicio FROM precio_producto pp WHERE pp.id_producto = p.id_producto "
                    + "AND pp.estado = 'Vigente' ORDER BY pp.id_precio DESC LIMIT 1) AS fecha_vigencia FROM producto p WHERE p.activo = 1 ORDER BY p.nombre", rs -> {
                Producto p = mapear(rs);
                java.sql.Date f = rs.getDate("fecha_vigencia");
                p.fechaVigencia = f == null ? null : f.toLocalDate();
                return p;
            });
            for (Producto p : lista) {
                p.promocion = Promocion.consultarPromocionActiva(con, p.idProducto);
            }
            return lista;
        }
    }

    /** Normal, Bajo (stock menor que el mínimo) o Agotado (stock igual a 0). */
    public String calcularEstadoStock() {
        if (stockActualKg.signum() == 0) {
            return "Agotado";
        }
        return stockActualKg.compareTo(stockMinimoKg) < 0 ? "Bajo" : "Normal";
    }

    public int getIdProducto() { return idProducto; }
    public String getNombre() { return nombre; }
    public BigDecimal getPrecioKg() { return precioKg; }
    public BigDecimal getStockActualKg() { return stockActualKg; }
    public BigDecimal getStockMinimoKg() { return stockMinimoKg; }
    public LocalDateTime getFechaUltimoMov() { return fechaUltimoMov; }
    public boolean isActivo() { return activo; }
    public String getEstadoStock() { return calcularEstadoStock(); }
    public BigDecimal getMargenMinimoPct() { return margenMinimoPct; }
    public java.time.LocalDate getFechaVigencia() { return fechaVigencia; }
    public Promocion getPromocion() { return promocion; }
    public BigDecimal getPrecioConDescuento() { return promocion == null ? null : promocion.calcularPrecioConDescuento(precioKg); }
}
