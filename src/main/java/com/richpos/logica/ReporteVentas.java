package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Reporte de ventas de un periodo por canal (módulo 05). */
public class ReporteVentas {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Fila de un bloque de detalle: día, medio de pago o producto. */
    public static class Fila {
        private final String etiqueta;
        private final BigDecimal cantidad;
        private final BigDecimal valor;

        Fila(String etiqueta, BigDecimal cantidad, BigDecimal valor) {
            this.etiqueta = etiqueta;
            this.cantidad = cantidad;
            this.valor = valor == null ? BigDecimal.ZERO : valor.setScale(0, RoundingMode.HALF_UP);
        }

        public String getEtiqueta() { return etiqueta; }
        public BigDecimal getCantidad() { return cantidad; }
        public BigDecimal getValor() { return valor; }
    }

    private int idReporte;
    private String codigo;
    private LocalDate fechaDesde;
    private LocalDate fechaHasta;
    private String canal;
    private int numPedidos;
    private BigDecimal totalBruto;
    private BigDecimal totalDescuentos;
    private BigDecimal totalNeto;
    private List<Fila> porDia = new ArrayList<>();
    private List<Fila> porMedio = new ArrayList<>();
    private List<Fila> porProducto = new ArrayList<>();

    /** Pedidos pagados y no cancelados del periodo y del canal (parámetros: desde, hasta, canal, canal). */
    static final String FILTRO = "p.estado_pago = 'Pagado' AND p.estado <> 'Cancelado' AND DATE(p.fecha) BETWEEN ? AND ? AND (? = 'Todos' OR p.metodo_entrega = ?) ";

    static ReporteVentas mapear(ResultSet rs) throws SQLException {
        ReporteVentas r = new ReporteVentas();
        r.idReporte = rs.getInt("id_reporte");
        r.codigo = rs.getString("codigo");
        r.fechaDesde = rs.getDate("fecha_desde").toLocalDate();
        r.fechaHasta = rs.getDate("fecha_hasta").toLocalDate();
        r.canal = rs.getString("canal");
        r.numPedidos = rs.getInt("num_pedidos");
        r.totalBruto = rs.getBigDecimal("total_bruto");
        r.totalDescuentos = rs.getBigDecimal("total_descuentos");
        r.totalNeto = rs.getBigDecimal("total_neto");
        return r;
    }

    /** Regla de HU-63: hay ventas pagadas en el periodo y el canal. */
    public static boolean verificarVentasPeriodo(LocalDate fechaDesde, LocalDate fechaHasta, String canal) throws SQLException {
        Integer n = Driver.consultarUno("SELECT COUNT(*) FROM pedido p WHERE " + FILTRO, rs -> rs.getInt(1), fechaDesde, fechaHasta, canal, canal);
        return n != null && n > 0;
    }

    private static BigDecimal cero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private void calcularDetalle(Connection con) throws SQLException {
        Object[] p = {fechaDesde, fechaHasta, canal, canal};
        porDia = Driver.consultar(con, "SELECT DATE(p.fecha) AS dia, COUNT(*) AS n, SUM(p.total) AS v FROM pedido p WHERE " + FILTRO + "GROUP BY DATE(p.fecha) ORDER BY dia",
                rs -> new Fila(rs.getDate("dia").toLocalDate().format(DMY), new BigDecimal(rs.getInt("n")), rs.getBigDecimal("v")), p);
        porMedio = Driver.consultar(con, "SELECT medio, COUNT(*) AS n, SUM(total) AS v FROM (SELECT p.total, COALESCE(p.medio_pago, (SELECT ce.medio_pago FROM cobro_entrega ce "
                + "JOIN entrega e ON e.id_entrega = ce.id_entrega JOIN paquete pq ON pq.id_paquete = e.id_paquete WHERE pq.id_pedido = p.id_pedido LIMIT 1), 'Sin dato') AS medio "
                + "FROM pedido p WHERE " + FILTRO + ") x GROUP BY medio ORDER BY medio",
                rs -> new Fila(rs.getString("medio"), new BigDecimal(rs.getInt("n")), rs.getBigDecimal("v")), p);
        porProducto = Driver.consultar(con, "SELECT pr.nombre, SUM(d.peso_kg) AS kg, SUM(d.subtotal - d.descuento) AS v FROM pedido p JOIN detalle_pedido d ON d.id_pedido = p.id_pedido "
                + "JOIN producto pr ON pr.id_producto = d.id_producto WHERE " + FILTRO + "GROUP BY pr.nombre ORDER BY v DESC",
                rs -> new Fila(rs.getString("nombre"), rs.getBigDecimal("kg"), rs.getBigDecimal("v")), p);
    }

    /** Calcula los totales, guarda el encabezado del reporte con código REP-AAAAMMDD-NN y arma los bloques de detalle. */
    public static ReporteVentas generarReporte(LocalDate fechaDesde, LocalDate fechaHasta, String canal, int idUsuario) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            ReporteVentas r = new ReporteVentas();
            r.fechaDesde = fechaDesde;
            r.fechaHasta = fechaHasta;
            r.canal = canal;
            Object[] p = {fechaDesde, fechaHasta, canal, canal};
            r.numPedidos = Driver.consultarUno(con, "SELECT COUNT(*) FROM pedido p WHERE " + FILTRO, rs -> rs.getInt(1), p);
            r.totalBruto = cero(Driver.consultarUno(con, "SELECT SUM(d.subtotal) FROM pedido p JOIN detalle_pedido d ON d.id_pedido = p.id_pedido WHERE " + FILTRO,
                    rs -> rs.getBigDecimal(1), p));
            r.totalDescuentos = cero(Driver.consultarUno(con, "SELECT SUM(d.descuento) FROM pedido p JOIN detalle_pedido d ON d.id_pedido = p.id_pedido WHERE " + FILTRO,
                    rs -> rs.getBigDecimal(1), p));
            r.totalNeto = r.totalBruto.subtract(r.totalDescuentos);
            String fecha = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
            int n = Driver.consultarUno(con, "SELECT COUNT(*) FROM reporte_ventas WHERE codigo LIKE ? FOR UPDATE", rs -> rs.getInt(1), "REP-" + fecha + "-%");
            r.codigo = String.format("REP-%s-%02d", fecha, n + 1);
            r.idReporte = Driver.ejecutar(con, "INSERT INTO reporte_ventas (codigo, fecha_desde, fecha_hasta, canal, num_pedidos, total_bruto, total_descuentos, total_neto, "
                    + "id_usuario, fecha_generacion) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())", r.codigo, fechaDesde, fechaHasta, canal, r.numPedidos, r.totalBruto,
                    r.totalDescuentos, r.totalNeto, idUsuario);
            r.calcularDetalle(con);
            con.commit();
            return r;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static List<ReporteVentas> consultarReportesGenerados() throws SQLException {
        return Driver.consultar("SELECT * FROM reporte_ventas ORDER BY id_reporte DESC LIMIT 20", ReporteVentas::mapear);
    }

    /** Encabezado guardado y detalle consultado con los mismos parámetros del reporte. */
    public static ReporteVentas buscar(int idReporte) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            ReporteVentas r = Driver.consultarUno(con, "SELECT * FROM reporte_ventas WHERE id_reporte = ?", ReporteVentas::mapear, idReporte);
            if (r != null) {
                r.calcularDetalle(con);
            }
            return r;
        }
    }

    private static String num(BigDecimal v) {
        return v == null ? "0" : v.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    /** Arma el archivo CSV (UTF-8 con BOM, separador punto y coma) con el encabezado y los tres bloques de detalle; null si no existe el reporte. */
    public static String exportarReporte(int idReporte, String formato) throws SQLException {
        ReporteVentas r = buscar(idReporte);
        if (r == null || !"CSV".equals(formato)) {
            return null;
        }
        StringBuilder sb = new StringBuilder("﻿");
        sb.append("Reporte de ventas;").append(r.codigo).append("\n");
        sb.append("Periodo;").append(r.fechaDesde.format(DMY)).append(" a ").append(r.fechaHasta.format(DMY)).append("\n");
        sb.append("Canal;").append(r.canal).append("\n");
        sb.append("Pedidos;").append(r.numPedidos).append("\n");
        sb.append("Total bruto;").append(num(r.totalBruto.setScale(0, RoundingMode.HALF_UP))).append("\n");
        sb.append("Descuentos;").append(num(r.totalDescuentos.setScale(0, RoundingMode.HALF_UP))).append("\n");
        sb.append("Total neto;").append(num(r.totalNeto.setScale(0, RoundingMode.HALF_UP))).append("\n\n");
        sb.append("Ventas por día\nDía;Pedidos;Valor neto\n");
        for (Fila f : r.porDia) {
            sb.append(f.etiqueta).append(";").append(num(f.cantidad)).append(";").append(num(f.valor)).append("\n");
        }
        sb.append("\nVentas por medio de pago\nMedio;Pedidos;Valor neto\n");
        for (Fila f : r.porMedio) {
            sb.append(f.etiqueta).append(";").append(num(f.cantidad)).append(";").append(num(f.valor)).append("\n");
        }
        sb.append("\nVentas por producto\nProducto;Kilos;Valor neto\n");
        for (Fila f : r.porProducto) {
            sb.append(f.etiqueta).append(";").append(num(f.cantidad)).append(";").append(num(f.valor)).append("\n");
        }
        return sb.toString();
    }

    public int getIdReporte() { return idReporte; }
    public String getCodigo() { return codigo; }
    public String getPeriodo() { return fechaDesde.format(DMY) + " a " + fechaHasta.format(DMY); }
    public String getCanal() { return canal; }
    public int getNumPedidos() { return numPedidos; }
    public BigDecimal getTotalBruto() { return totalBruto; }
    public BigDecimal getTotalDescuentos() { return totalDescuentos; }
    public BigDecimal getTotalNeto() { return totalNeto; }
    public List<Fila> getPorDia() { return porDia; }
    public List<Fila> getPorMedio() { return porMedio; }
    public List<Fila> getPorProducto() { return porProducto; }
}
