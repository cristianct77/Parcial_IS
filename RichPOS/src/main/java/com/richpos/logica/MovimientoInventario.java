package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Entrada, salida o merma de inventario con su saldo (kardex). */
public class MovimientoInventario {

    private int idMovimiento;
    private int idProducto;
    private String nombreProducto;
    private String tipo;
    private BigDecimal cantidadKg;
    private BigDecimal saldoKg;

    private static MovimientoInventario registrar(Connection con, int idProducto, String tipo, BigDecimal cantidadKg, BigDecimal costoKg,
                                                  String documento, int idReferencia, int idUsuario) throws SQLException {
        BigDecimal delta = "ENTRADA".equals(tipo) ? cantidadKg : cantidadKg.negate();
        BigDecimal saldo = Producto.actualizarStock(con, idProducto, delta);
        if (saldo == null) {
            return null;
        }
        MovimientoInventario m = new MovimientoInventario();
        m.idProducto = idProducto;
        m.tipo = tipo;
        m.cantidadKg = cantidadKg;
        m.saldoKg = saldo;
        m.idMovimiento = Driver.ejecutar(con, "INSERT INTO movimiento_inventario (id_producto, id_usuario, tipo, cantidad_kg, saldo_kg, costo_kg, documento_origen, id_referencia, fecha) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())", idProducto, idUsuario, tipo, cantidadKg, saldo, costoKg, documento, idReferencia);
        AlertaStock.evaluarAlerta(con, idProducto);
        return m;
    }

    // ------------------------------------------------------------------ módulo 04: costo por kilo
    /** Costo por kilo de un producto en un periodo, con el precio vigente y el margen que resulta. */
    public static class CostoProducto {
        private int idProducto;
        private String nombreProducto;
        private BigDecimal ultimoCosto;
        private BigDecimal costoPromedio;
        private BigDecimal kilosEntrada;
        private BigDecimal precioVigente;
        private BigDecimal margenMinimo;

        public BigDecimal getMargen() {
            return costoPromedio == null || costoPromedio.signum() == 0 ? null
                    : precioVigente.subtract(costoPromedio).multiply(new BigDecimal("100")).divide(costoPromedio, 1, java.math.RoundingMode.HALF_UP);
        }

        public boolean isMargenBajo() {
            BigDecimal m = getMargen();
            return m != null && margenMinimo != null && m.compareTo(margenMinimo) < 0;
        }

        public int getIdProducto() { return idProducto; }
        public String getNombreProducto() { return nombreProducto; }
        public BigDecimal getUltimoCosto() { return ultimoCosto; }
        public BigDecimal getCostoPromedio() { return costoPromedio; }
        public BigDecimal getKilosEntrada() { return kilosEntrada; }
        public BigDecimal getPrecioVigente() { return precioVigente; }
        public BigDecimal getMargenMinimo() { return margenMinimo; }
    }

    /** Último costo y costo promedio ponderado de las entradas del periodo (Σ kg × costo ÷ Σ kg) por producto activo. */
    public static List<CostoProducto> consultarCostoPorKilo(java.time.LocalDate fechaDesde, java.time.LocalDate fechaHasta) throws SQLException {
        return Driver.consultar("SELECT p.id_producto, p.nombre, p.precio_kg, p.margen_minimo_pct, "
                + "(SELECT SUM(m.cantidad_kg * m.costo_kg) / SUM(m.cantidad_kg) FROM movimiento_inventario m WHERE m.id_producto = p.id_producto AND m.tipo = 'ENTRADA' "
                + " AND m.costo_kg IS NOT NULL AND DATE(m.fecha) BETWEEN ? AND ?) AS costo_promedio, "
                + "(SELECT SUM(m.cantidad_kg) FROM movimiento_inventario m WHERE m.id_producto = p.id_producto AND m.tipo = 'ENTRADA' "
                + " AND m.costo_kg IS NOT NULL AND DATE(m.fecha) BETWEEN ? AND ?) AS kilos, "
                + "(SELECT m.costo_kg FROM movimiento_inventario m WHERE m.id_producto = p.id_producto AND m.tipo = 'ENTRADA' AND m.costo_kg IS NOT NULL "
                + " AND DATE(m.fecha) <= ? ORDER BY m.fecha DESC, m.id_movimiento DESC LIMIT 1) AS ultimo_costo "
                + "FROM producto p WHERE p.activo = 1 ORDER BY p.nombre", rs -> {
            CostoProducto c = new CostoProducto();
            c.idProducto = rs.getInt("id_producto");
            c.nombreProducto = rs.getString("nombre");
            c.precioVigente = rs.getBigDecimal("precio_kg");
            c.margenMinimo = rs.getBigDecimal("margen_minimo_pct");
            BigDecimal cp = rs.getBigDecimal("costo_promedio");
            c.costoPromedio = cp == null ? null : cp.setScale(0, java.math.RoundingMode.HALF_UP);
            c.kilosEntrada = rs.getBigDecimal("kilos");
            c.ultimoCosto = rs.getBigDecimal("ultimo_costo");
            return c;
        }, fechaDesde, fechaHasta, fechaDesde, fechaHasta, fechaHasta);
    }

    /** Último costo por kilo registrado en una entrada del producto, o null si no tiene entradas con costo. */
    public static BigDecimal consultarUltimoCosto(Connection con, int idProducto) throws SQLException {
        return Driver.consultarUno(con, "SELECT costo_kg FROM movimiento_inventario WHERE id_producto = ? AND tipo = 'ENTRADA' AND costo_kg IS NOT NULL "
                + "ORDER BY fecha DESC, id_movimiento DESC LIMIT 1", rs -> rs.getBigDecimal(1), idProducto);
    }

    /** Módulo 05: costo promedio ponderado de todas las entradas del producto hasta la fecha indicada (0 si no hay entradas con costo). */
    public static BigDecimal calcularCostoPromedio(Connection con, int idProducto, java.time.LocalDate hasta) throws SQLException {
        BigDecimal c = Driver.consultarUno(con, "SELECT SUM(cantidad_kg * costo_kg) / SUM(cantidad_kg) FROM movimiento_inventario WHERE id_producto = ? "
                + "AND tipo = 'ENTRADA' AND costo_kg IS NOT NULL AND DATE(fecha) <= ?", rs -> rs.getBigDecimal(1), idProducto, hasta);
        return c == null ? BigDecimal.ZERO : c;
    }

    // ------------------------------------------------------------------ entradas
    /** Regla: factura del lote Conciliada y lote sin ingresar (estado Pesado). */
    public static boolean verificarFacturaConciliada(int idLote) throws SQLException {
        return "Conciliada".equals(Driver.consultarUno("SELECT f.estado FROM factura f JOIN lote l ON l.id_lote = f.id_lote WHERE f.id_lote = ? AND l.estado = 'Pesado'",
                rs -> rs.getString(1), idLote));
    }

    /** Crea un movimiento de entrada por producto del lote, suma el stock, deja el lote Ingresado y cierra la orden si todos sus lotes ingresaron. */
    public static List<MovimientoInventario> registrarEntrada(int idLote, int idUsuario) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            List<MovimientoInventario> lista = new ArrayList<>();
            for (Lote.DetalleLote d : Lote.consultarDetalle(con, idLote)) {
                BigDecimal costo = Driver.consultarUno(con, "SELECT df.valor_kg FROM detalle_factura df JOIN factura f ON f.id_factura = df.id_factura "
                        + "WHERE f.id_lote = ? AND df.id_producto = ?", rs -> rs.getBigDecimal(1), idLote, d.getIdProducto());
                MovimientoInventario m = registrar(con, d.getIdProducto(), "ENTRADA", d.getPesoKg(), costo, "LOTE", idLote, idUsuario);
                m.nombreProducto = d.getNombreProducto();
                lista.add(m);
            }
            Driver.ejecutar(con, "UPDATE lote SET estado = 'Ingresado' WHERE id_lote = ?", idLote);
            Lote l = Lote.buscar(con, idLote);
            int pendientes = Driver.consultarUno(con, "SELECT COUNT(*) FROM lote WHERE id_orden = ? AND estado NOT IN ('Ingresado','Rechazado')", rs -> rs.getInt(1), l.getIdOrden());
            if (pendientes == 0) {
                OrdenCompra.actualizarEstado(con, l.getIdOrden(), "Cerrada");
            }
            con.commit();
            return lista;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    // ------------------------------------------------------------------ salidas
    /** Kilos por producto del paquete: peso real de los cortes o, si no se registró, el peso del pedido. */
    private static Map<Integer, BigDecimal> pesosPaquete(Connection con, int idPaquete) throws SQLException {
        Map<Integer, BigDecimal> pesos = new LinkedHashMap<>();
        Paquete p = Driver.consultarUno(con, Paquete.SELECT + "WHERE pq.id_paquete = ?", Paquete::mapear, idPaquete);
        Map<Integer, BigDecimal> cortes = new LinkedHashMap<>();
        for (Object[] f : Driver.consultar(con, "SELECT id_producto, SUM(peso_kg) FROM corte WHERE id_paquete = ? GROUP BY id_producto",
                rs -> new Object[]{rs.getInt(1), rs.getBigDecimal(2)}, idPaquete)) {
            cortes.put((Integer) f[0], (BigDecimal) f[1]);
        }
        for (Pedido.DetallePedido d : Pedido.buscar(con, p.getIdPedido()).getDetalle()) {
            if (cortes.containsKey(d.getIdProducto()) || cortes.isEmpty()) {
                BigDecimal real = cortes.get(d.getIdProducto());
                pesos.merge(d.getIdProducto(), real != null ? real : d.getPesoKg(), BigDecimal::add);
            }
        }
        return pesos;
    }

    /** Regla: el paquete no tiene salida registrada y hay stock suficiente. Retorna el mensaje de error o null si cumple. */
    public static String verificarSalidaPendiente(int idPaquete) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            if (Driver.consultarUno(con, "SELECT id_movimiento FROM movimiento_inventario WHERE documento_origen = 'PAQUETE' AND id_referencia = ? LIMIT 1",
                    rs -> rs.getInt(1), idPaquete) != null) {
                return "El paquete ya tiene la salida de inventario registrada.";
            }
            for (Map.Entry<Integer, BigDecimal> e : pesosPaquete(con, idPaquete).entrySet()) {
                Producto pr = Producto.buscar(con, e.getKey());
                if (pr.getStockActualKg().compareTo(e.getValue()) < 0) {
                    return "Stock insuficiente de " + pr.getNombre() + " (" + pr.getStockActualKg() + " kg). Se avisa al administrador.";
                }
            }
            return null;
        }
    }

    /** Crea un movimiento de salida por producto del paquete y descuenta el stock (una sola transacción). */
    public static List<MovimientoInventario> registrarSalida(int idPaquete, int idUsuario) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            List<MovimientoInventario> lista = new ArrayList<>();
            for (Map.Entry<Integer, BigDecimal> e : pesosPaquete(con, idPaquete).entrySet()) {
                MovimientoInventario m = registrar(con, e.getKey(), "SALIDA", e.getValue(), null, "PAQUETE", idPaquete, idUsuario);
                if (m == null) {
                    Driver.revertir(con);
                    return null;
                }
                m.nombreProducto = Producto.buscar(con, e.getKey()).getNombre();
                lista.add(m);
            }
            con.commit();
            return lista;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    /** Movimiento de salida tipo MERMA dentro de la transacción de la merma. */
    public static boolean registrarSalidaMerma(Connection con, int idMerma, int idProducto, BigDecimal pesoKg, int idUsuario) throws SQLException {
        return registrar(con, idProducto, "MERMA", pesoKg, null, "MERMA", idMerma, idUsuario) != null;
    }

    public int getIdMovimiento() { return idMovimiento; }
    public String getCodigo() { return String.format("MOV-%03d", idMovimiento); }
    public int getIdProducto() { return idProducto; }
    public String getNombreProducto() { return nombreProducto; }
    public String getTipo() { return tipo; }
    public BigDecimal getCantidadKg() { return cantidadKg; }
    public BigDecimal getSaldoKg() { return saldoKg; }
}
