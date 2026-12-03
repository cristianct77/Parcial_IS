package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/** Producto perdido por deterioro, vencimiento o sustitución. */
public class Merma {

    public static final BigDecimal LIMITE_APROBACION_KG = new BigDecimal("5");

    private int idMerma;
    private String nombreProducto;
    private Integer idLote;
    private BigDecimal pesoKg;
    private String motivo;
    private String descripcion;
    private String estado;
    private LocalDateTime fecha;

    /** Regla: el peso de la merma no puede superar el stock disponible. */
    public static boolean verificarStockDisponible(int idProducto, BigDecimal pesoKg) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            Producto p = Producto.buscar(con, idProducto);
            return p != null && p.getStockActualKg().compareTo(pesoKg) >= 0;
        }
    }

    /**
     * Registra la merma. Hasta 5 kg queda Registrada, se crea el movimiento MERMA y se descuenta el stock;
     * más de 5 kg queda Pendiente de aprobación del administrador y no afecta el stock.
     */
    public static Merma registrarMerma(int idProducto, Integer idLote, BigDecimal pesoKg, String motivo, String descripcion, int idUsuario) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            Merma m = new Merma();
            m.pesoKg = pesoKg;
            m.motivo = motivo;
            m.idLote = idLote;
            m.estado = pesoKg.compareTo(LIMITE_APROBACION_KG) > 0 ? "Pendiente" : "Registrada";
            m.idMerma = Driver.ejecutar(con, "INSERT INTO merma (id_producto, id_lote, id_usuario, peso_kg, motivo, descripcion, estado, fecha) VALUES (?, ?, ?, ?, ?, ?, ?, NOW())",
                    idProducto, idLote, idUsuario, pesoKg, motivo, descripcion == null || descripcion.isBlank() ? null : descripcion.trim(), m.estado);
            if ("Registrada".equals(m.estado) && !MovimientoInventario.registrarSalidaMerma(con, m.idMerma, idProducto, pesoKg, idUsuario)) {
                Driver.revertir(con);
                return null;
            }
            con.commit();
            return m;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static List<Merma> consultarRecientes() throws SQLException {
        return Driver.consultar("SELECT m.*, p.nombre FROM merma m JOIN producto p ON p.id_producto = m.id_producto ORDER BY m.id_merma DESC LIMIT 15", rs -> {
            Merma m = new Merma();
            m.idMerma = rs.getInt("id_merma");
            m.nombreProducto = rs.getString("nombre");
            int l = rs.getInt("id_lote");
            m.idLote = rs.wasNull() ? null : l;
            m.pesoKg = rs.getBigDecimal("peso_kg");
            m.motivo = rs.getString("motivo");
            m.descripcion = rs.getString("descripcion");
            m.estado = rs.getString("estado");
            Timestamp t = rs.getTimestamp("fecha");
            m.fecha = t == null ? null : t.toLocalDateTime();
            return m;
        });
    }

    public int getIdMerma() { return idMerma; }
    public String getNombreProducto() { return nombreProducto; }
    public Integer getIdLote() { return idLote; }
    public BigDecimal getPesoKg() { return pesoKg; }
    public String getMotivo() { return motivo; }
    public String getDescripcion() { return descripcion; }
    public String getEstado() { return estado; }
    public LocalDateTime getFecha() { return fecha; }
}
