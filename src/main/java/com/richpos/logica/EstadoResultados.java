package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Estado de resultados de un periodo (módulo 05). Estados: Calculado, Aprobado, Reemplazado. */
public class EstadoResultados {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private int idEstado;
    private LocalDate fechaDesde;
    private LocalDate fechaHasta;
    private BigDecimal ventasNetas;
    private BigDecimal costoVentas;
    private BigDecimal mermas;
    private BigDecimal gastos;
    private BigDecimal utilidadBruta;
    private BigDecimal utilidadNeta;
    private BigDecimal margenNetoPct;
    private String estado;

    static EstadoResultados mapear(ResultSet rs) throws SQLException {
        EstadoResultados e = new EstadoResultados();
        e.idEstado = rs.getInt("id_estado");
        e.fechaDesde = rs.getDate("fecha_desde").toLocalDate();
        e.fechaHasta = rs.getDate("fecha_hasta").toLocalDate();
        e.ventasNetas = rs.getBigDecimal("ventas_netas");
        e.costoVentas = rs.getBigDecimal("costo_ventas");
        e.mermas = rs.getBigDecimal("mermas");
        e.gastos = rs.getBigDecimal("gastos");
        e.utilidadBruta = rs.getBigDecimal("utilidad_bruta");
        e.utilidadNeta = rs.getBigDecimal("utilidad_neta");
        e.margenNetoPct = rs.getBigDecimal("margen_neto_pct");
        e.estado = rs.getString("estado");
        return e;
    }

    /** Regla de HU-66: no hay cajas Abiertas en el periodo. Retorna el mensaje de error o null si cumple. */
    public static String verificarCierresCompletos(LocalDate fechaDesde, LocalDate fechaHasta) throws SQLException {
        java.sql.Date f = Driver.consultarUno("SELECT fecha FROM caja_diaria WHERE estado = 'Abierta' AND fecha BETWEEN ? AND ? ORDER BY fecha LIMIT 1",
                rs -> rs.getDate(1), fechaDesde, fechaHasta);
        return f == null ? null : "Cierre la caja del " + f.toLocalDate().format(DMY) + " antes de calcular la utilidad.";
    }

    /** Kilos de un tipo de movimiento en el periodo valorizados al costo promedio ponderado de cada producto. */
    private static BigDecimal valorizar(Connection con, String tipo, LocalDate desde, LocalDate hasta) throws SQLException {
        List<Object[]> filas = Driver.consultar(con, "SELECT id_producto, SUM(cantidad_kg) FROM movimiento_inventario WHERE tipo = ? AND DATE(fecha) BETWEEN ? AND ? "
                + "GROUP BY id_producto", rs -> new Object[]{rs.getInt(1), rs.getBigDecimal(2)}, tipo, desde, hasta);
        BigDecimal total = BigDecimal.ZERO;
        for (Object[] f : filas) {
            total = total.add(((BigDecimal) f[1]).multiply(MovimientoInventario.calcularCostoPromedio(con, (Integer) f[0], hasta)));
        }
        return total.setScale(0, RoundingMode.HALF_UP);
    }

    /** Calcula ventas netas, costo de ventas, mermas, gastos, utilidad y margen, y guarda el estado de resultados del periodo. */
    public static EstadoResultados calcularUtilidad(LocalDate fechaDesde, LocalDate fechaHasta, int idUsuario) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            EstadoResultados e = new EstadoResultados();
            e.fechaDesde = fechaDesde;
            e.fechaHasta = fechaHasta;
            BigDecimal v = Driver.consultarUno(con, "SELECT SUM(d.subtotal - d.descuento) FROM pedido p JOIN detalle_pedido d ON d.id_pedido = p.id_pedido WHERE "
                    + ReporteVentas.FILTRO, rs -> rs.getBigDecimal(1), fechaDesde, fechaHasta, "Todos", "Todos");
            e.ventasNetas = v == null ? BigDecimal.ZERO : v.setScale(0, RoundingMode.HALF_UP);
            e.costoVentas = valorizar(con, "SALIDA", fechaDesde, fechaHasta);
            e.mermas = valorizar(con, "MERMA", fechaDesde, fechaHasta);
            BigDecimal g = Driver.consultarUno(con, "SELECT SUM(valor) FROM gasto_operativo WHERE estado IN ('Registrado', 'Aprobado') AND fecha_gasto BETWEEN ? AND ?",
                    rs -> rs.getBigDecimal(1), fechaDesde, fechaHasta);
            e.gastos = g == null ? BigDecimal.ZERO : g.setScale(0, RoundingMode.HALF_UP);
            e.utilidadBruta = e.ventasNetas.subtract(e.costoVentas).subtract(e.mermas);
            e.utilidadNeta = e.utilidadBruta.subtract(e.gastos);
            e.margenNetoPct = e.ventasNetas.signum() == 0 ? BigDecimal.ZERO
                    : e.utilidadNeta.multiply(new BigDecimal("100")).divide(e.ventasNetas, 1, RoundingMode.HALF_UP);
            Driver.ejecutar(con, "UPDATE estado_resultados SET estado = 'Reemplazado' WHERE fecha_desde = ? AND fecha_hasta = ? AND estado = 'Calculado'", fechaDesde, fechaHasta);
            e.idEstado = Driver.ejecutar(con, "INSERT INTO estado_resultados (fecha_desde, fecha_hasta, ventas_netas, costo_ventas, mermas, gastos, utilidad_bruta, utilidad_neta, "
                    + "margen_neto_pct, id_usuario, fecha_calculo, estado) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), 'Calculado')", fechaDesde, fechaHasta, e.ventasNetas,
                    e.costoVentas, e.mermas, e.gastos, e.utilidadBruta, e.utilidadNeta, e.margenNetoPct, idUsuario);
            e.estado = "Calculado";
            con.commit();
            return e;
        } catch (SQLException ex) {
            Driver.revertir(con);
            throw ex;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static List<EstadoResultados> consultarRecientes() throws SQLException {
        return Driver.consultar("SELECT * FROM estado_resultados WHERE estado <> 'Reemplazado' ORDER BY id_estado DESC LIMIT 10", EstadoResultados::mapear);
    }

    public int getIdEstado() { return idEstado; }
    public String getPeriodo() { return fechaDesde.format(DMY) + " a " + fechaHasta.format(DMY); }
    public BigDecimal getVentasNetas() { return ventasNetas; }
    public BigDecimal getCostoVentas() { return costoVentas; }
    public BigDecimal getMermas() { return mermas; }
    public BigDecimal getGastos() { return gastos; }
    public BigDecimal getUtilidadBruta() { return utilidadBruta; }
    public BigDecimal getUtilidadNeta() { return utilidadNeta; }
    public BigDecimal getMargenNetoPct() { return margenNetoPct; }
    public String getEstado() { return estado; }
}
