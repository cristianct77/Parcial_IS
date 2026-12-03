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

/** Caja de un día (módulo 05). Estados: Abierta, Cerrada, Con diferencia, Aprobada. */
public class CajaDiaria {

    public static final BigDecimal TOLERANCIA = new BigDecimal("2000");
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private int idCaja;
    private LocalDate fecha;
    private String usuarioApertura;
    private BigDecimal baseInicial;
    private LocalDateTime horaApertura;
    private LocalDateTime horaCierre;
    private BigDecimal ventasEfectivo = BigDecimal.ZERO;
    private BigDecimal cobrosEfectivo = BigDecimal.ZERO;
    private BigDecimal gastosEfectivo = BigDecimal.ZERO;
    private BigDecimal pagosEfectivo = BigDecimal.ZERO;
    private BigDecimal efectivoEsperado;
    private BigDecimal efectivoContado;
    private BigDecimal totalTransferencias = BigDecimal.ZERO;
    private BigDecimal diferencia;
    private String observacion;
    private String estado;

    static CajaDiaria mapear(ResultSet rs) throws SQLException {
        CajaDiaria c = new CajaDiaria();
        c.idCaja = rs.getInt("id_caja");
        c.fecha = rs.getDate("fecha").toLocalDate();
        c.usuarioApertura = rs.getString("nombre_usuario");
        c.baseInicial = rs.getBigDecimal("base_inicial");
        c.horaApertura = rs.getTimestamp("hora_apertura").toLocalDateTime();
        Timestamp t = rs.getTimestamp("hora_cierre");
        c.horaCierre = t == null ? null : t.toLocalDateTime();
        c.efectivoEsperado = rs.getBigDecimal("efectivo_esperado");
        c.efectivoContado = rs.getBigDecimal("efectivo_contado");
        c.diferencia = rs.getBigDecimal("diferencia");
        c.observacion = rs.getString("observacion");
        c.estado = rs.getString("estado");
        if (rs.getBigDecimal("ventas_efectivo") != null) {
            c.ventasEfectivo = rs.getBigDecimal("ventas_efectivo");
            c.cobrosEfectivo = rs.getBigDecimal("cobros_efectivo");
            c.gastosEfectivo = rs.getBigDecimal("gastos_efectivo");
            c.pagosEfectivo = rs.getBigDecimal("pagos_efectivo");
            c.totalTransferencias = rs.getBigDecimal("total_transferencias");
        }
        return c;
    }

    private static final String SELECT = "SELECT c.*, u.nombre_usuario FROM caja_diaria c JOIN usuario u ON u.id_usuario = c.id_usuario_apertura ";

    public static CajaDiaria buscarPorFecha(Connection con, LocalDate fecha) throws SQLException {
        return Driver.consultarUno(con, SELECT + "WHERE c.fecha = ?", CajaDiaria::mapear, fecha);
    }

    /** Regla de HU-82: la caja de la fecha no existe. Retorna el mensaje de error o null si cumple. */
    public static String verificarCajaSinAbrir(LocalDate fecha) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            CajaDiaria c = buscarPorFecha(con, fecha);
            return c == null ? null : "La caja de hoy ya fue abierta por " + c.usuarioApertura + " a las " + c.horaApertura.format(HM) + ".";
        }
    }

    public static CajaDiaria abrirCaja(BigDecimal baseInicial, int idUsuario) throws SQLException {
        Driver.ejecutar("INSERT INTO caja_diaria (fecha, id_usuario_apertura, base_inicial, hora_apertura, estado) VALUES (CURDATE(), ?, ?, NOW(), 'Abierta')",
                idUsuario, baseInicial);
        return consultarResumenCaja(LocalDate.now());
    }

    /** Id de la caja Abierta de la fecha, o null. */
    public static Integer consultarCajaAbierta(Connection con, LocalDate fecha) throws SQLException {
        return Driver.consultarUno(con, "SELECT id_caja FROM caja_diaria WHERE fecha = ? AND estado = 'Abierta'", rs -> rs.getInt(1), fecha);
    }

    private static BigDecimal suma(Connection con, String sql, Object... p) throws SQLException {
        BigDecimal v = Driver.consultarUno(con, sql, rs -> rs.getBigDecimal(1), p);
        return v == null ? BigDecimal.ZERO : v;
    }

    /** Calcula los componentes del efectivo del día con los registros de los módulos 01, 02 y 05. */
    private void calcularMovimientos(Connection con) throws SQLException {
        ventasEfectivo = suma(con, "SELECT SUM(total) FROM pedido WHERE DATE(fecha) = ? AND estado_pago = 'Pagado' AND medio_pago = 'Efectivo' AND estado <> 'Cancelado'", fecha);
        cobrosEfectivo = suma(con, "SELECT SUM(valor_saldo) FROM cobro_entrega WHERE DATE(fecha_cobro) = ? AND medio_pago = 'Efectivo'", fecha);
        gastosEfectivo = suma(con, "SELECT SUM(valor) FROM gasto_operativo WHERE id_caja = ? AND medio_pago = 'Efectivo' AND estado <> 'Rechazado'", idCaja);
        pagosEfectivo = suma(con, "SELECT SUM(valor) FROM pago_proveedor WHERE id_caja = ? AND medio_pago = 'Efectivo'", idCaja);
        totalTransferencias = suma(con, "SELECT SUM(total) FROM pedido WHERE DATE(fecha) = ? AND estado_pago = 'Pagado' AND medio_pago = 'Transferencia' AND estado <> 'Cancelado'", fecha)
                .add(suma(con, "SELECT SUM(valor_saldo) FROM cobro_entrega WHERE DATE(fecha_cobro) = ? AND medio_pago = 'Transferencia'", fecha));
        efectivoEsperado = calcularEfectivoEsperado();
    }

    /** Efectivo esperado = base + ventas en efectivo + cobros en efectivo − gastos en efectivo − pagos en efectivo. */
    public BigDecimal calcularEfectivoEsperado() {
        return baseInicial.add(ventasEfectivo).add(cobrosEfectivo).subtract(gastosEfectivo).subtract(pagosEfectivo);
    }

    /** Resumen de la caja de la fecha; si sigue abierta, los valores se calculan en ese momento. */
    public static CajaDiaria consultarResumenCaja(LocalDate fecha) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            CajaDiaria c = buscarPorFecha(con, fecha);
            if (c != null && "Abierta".equals(c.estado)) {
                c.calcularMovimientos(con);
            }
            return c;
        }
    }

    /** Regla de HU-68: la caja está Abierta. */
    public static boolean verificarCajaAbierta(int idCaja) throws SQLException {
        return "Abierta".equals(Driver.consultarUno("SELECT estado FROM caja_diaria WHERE id_caja = ?", rs -> rs.getString(1), idCaja));
    }

    /** Calcula la diferencia contra el efectivo contado y cierra la caja: Cerrada si |diferencia| ≤ $2.000, Con diferencia en otro caso. */
    public static Resultado cerrarCaja(int idCaja, BigDecimal efectivoContado, String observacion, int idUsuario) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            CajaDiaria c = Driver.consultarUno(con, SELECT + "WHERE c.id_caja = ? AND c.estado = 'Abierta' FOR UPDATE", CajaDiaria::mapear, idCaja);
            if (c == null) {
                Driver.revertir(con);
                return Resultado.error("No hay una caja abierta para hoy.");
            }
            c.calcularMovimientos(con);
            c.efectivoContado = efectivoContado;
            c.diferencia = efectivoContado.subtract(c.efectivoEsperado);
            boolean conDiferencia = c.diferencia.abs().compareTo(TOLERANCIA) > 0;
            if (conDiferencia && (observacion == null || observacion.isBlank())) {
                Driver.revertir(con);
                return Resultado.error("La diferencia es de " + Formato.pesos(c.diferencia) + ": escriba la observación antes de cerrar.");
            }
            c.estado = conDiferencia ? "Con diferencia" : "Cerrada";
            Driver.ejecutar(con, "UPDATE caja_diaria SET id_usuario_cierre = ?, hora_cierre = NOW(), ventas_efectivo = ?, cobros_efectivo = ?, gastos_efectivo = ?, "
                    + "pagos_efectivo = ?, efectivo_esperado = ?, efectivo_contado = ?, total_transferencias = ?, diferencia = ?, observacion = ?, estado = ? WHERE id_caja = ?",
                    idUsuario, c.ventasEfectivo, c.cobrosEfectivo, c.gastosEfectivo, c.pagosEfectivo, c.efectivoEsperado, efectivoContado, c.totalTransferencias,
                    c.diferencia, observacion == null || observacion.isBlank() ? null : observacion.trim(), c.estado, idCaja);
            con.commit();
            return Resultado.ok("Caja del " + c.fecha.format(DMY) + " " + (conDiferencia ? "cerrada Con diferencia" : "Cerrada") + ": esperado "
                    + Formato.pesos(c.efectivoEsperado) + ", contado " + Formato.pesos(efectivoContado)
                    + ", diferencia " + Formato.pesos(c.diferencia) + ".");
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public int getIdCaja() { return idCaja; }
    public LocalDate getFecha() { return fecha; }
    public String getFechaTexto() { return fecha.format(DMY); }
    public String getUsuarioApertura() { return usuarioApertura; }
    public BigDecimal getBaseInicial() { return baseInicial; }
    public String getHoraAperturaTexto() { return horaApertura.format(HM); }
    public String getHoraCierreTexto() { return horaCierre == null ? "" : horaCierre.format(HM); }
    public BigDecimal getVentasEfectivo() { return ventasEfectivo; }
    public BigDecimal getCobrosEfectivo() { return cobrosEfectivo; }
    public BigDecimal getGastosEfectivo() { return gastosEfectivo; }
    public BigDecimal getPagosEfectivo() { return pagosEfectivo; }
    public BigDecimal getEfectivoEsperado() { return efectivoEsperado; }
    public BigDecimal getEfectivoContado() { return efectivoContado; }
    public BigDecimal getTotalTransferencias() { return totalTransferencias; }
    public BigDecimal getDiferencia() { return diferencia; }
    public String getObservacion() { return observacion; }
    public String getEstado() { return estado; }
}
