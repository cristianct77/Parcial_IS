package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Gasto operativo del negocio (módulo 05). Estados: Registrado, Pendiente, Aprobado, Rechazado. */
public class GastoOperativo {

    public static final BigDecimal LIMITE_APROBACION = new BigDecimal("500000");
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private int idGasto;
    private String categoria;
    private String descripcion;
    private BigDecimal valor;
    private LocalDate fechaGasto;
    private String medioPago;
    private String numeroSoporte;
    private String estado;
    private String motivoRechazo;
    private String usuarioRegistra;

    static GastoOperativo mapear(ResultSet rs) throws SQLException {
        GastoOperativo g = new GastoOperativo();
        g.idGasto = rs.getInt("id_gasto");
        g.categoria = rs.getString("categoria");
        g.descripcion = rs.getString("descripcion");
        g.valor = rs.getBigDecimal("valor");
        g.fechaGasto = rs.getDate("fecha_gasto").toLocalDate();
        g.medioPago = rs.getString("medio_pago");
        g.numeroSoporte = rs.getString("numero_soporte");
        g.estado = rs.getString("estado");
        g.motivoRechazo = rs.getString("motivo_rechazo");
        g.usuarioRegistra = rs.getString("nombre_usuario");
        return g;
    }

    private static final String SELECT = "SELECT g.*, c.nombre AS categoria, u.nombre_usuario FROM gasto_operativo g "
            + "JOIN categoria_gasto c ON c.id_categoria = g.id_categoria JOIN usuario u ON u.id_usuario = g.id_usuario_registra ";

    public static String codigo(int idGasto) {
        return String.format("GAS-%04d", idGasto);
    }

    /** Regla de HU-65: un gasto en efectivo necesita la caja de su fecha Abierta. Retorna el mensaje de error o null si cumple. */
    public static String verificarCajaParaGasto(LocalDate fechaGasto, String medioPago) throws SQLException {
        if (!"Efectivo".equals(medioPago)) {
            return null;
        }
        try (Connection con = Driver.solicitarConexion()) {
            return CajaDiaria.consultarCajaAbierta(con, fechaGasto) == null ? "No hay caja abierta para registrar un gasto en efectivo." : null;
        }
    }

    /** Guarda el gasto: hasta $500.000 queda Registrado; más queda Pendiente de aprobación del administrador. */
    public static Resultado registrarGasto(int idCategoria, String descripcion, BigDecimal valor, LocalDate fechaGasto, String medioPago,
                                           String numeroSoporte, int idUsuario) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            Integer idCaja = "Efectivo".equals(medioPago) ? CajaDiaria.consultarCajaAbierta(con, fechaGasto) : null;
            String estado = valor.compareTo(LIMITE_APROBACION) > 0 ? "Pendiente" : "Registrado";
            int id = Driver.ejecutar(con, "INSERT INTO gasto_operativo (id_categoria, descripcion, valor, fecha_gasto, medio_pago, numero_soporte, id_caja, "
                    + "id_usuario_registra, fecha_registro, estado) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW(), ?)", idCategoria, descripcion.trim(), valor, fechaGasto,
                    medioPago, numeroSoporte.trim(), idCaja, idUsuario, estado);
            return Resultado.ok("Gasto " + codigo(id) + " " + ("Pendiente".equals(estado) ? "registrado como Pendiente de aprobación del administrador (mayor a $500.000)." : "Registrado."));
        }
    }

    public static List<GastoOperativo> consultarGastosPendientes() throws SQLException {
        return Driver.consultar(SELECT + "WHERE g.estado = 'Pendiente' ORDER BY g.fecha_gasto", GastoOperativo::mapear);
    }

    /** Regla de HU-86: el gasto sigue Pendiente. */
    public static boolean verificarGastoPendiente(int idGasto) throws SQLException {
        return "Pendiente".equals(Driver.consultarUno("SELECT estado FROM gasto_operativo WHERE id_gasto = ?", rs -> rs.getString(1), idGasto));
    }

    public static Resultado decidirGasto(int idGasto, String decision, String motivo, int idUsuario) throws SQLException {
        String estado = "Aprobar".equals(decision) ? "Aprobado" : "Rechazado";
        int n = Driver.ejecutar("UPDATE gasto_operativo SET estado = ?, motivo_rechazo = ?, id_usuario_aprueba = ? WHERE id_gasto = ? AND estado = 'Pendiente'",
                estado, "Rechazado".equals(estado) ? motivo.trim() : null, idUsuario, idGasto);
        return n == 0 ? Resultado.error("El gasto ya no está pendiente.") : Resultado.ok("Gasto " + codigo(idGasto) + " " + estado + ".");
    }

    public static List<GastoOperativo> consultarGastos(LocalDate fechaDesde, LocalDate fechaHasta, Integer idCategoria) throws SQLException {
        return Driver.consultar(SELECT + "WHERE g.fecha_gasto BETWEEN ? AND ? AND (? IS NULL OR g.id_categoria = ?) ORDER BY g.fecha_gasto, g.id_gasto",
                GastoOperativo::mapear, fechaDesde, fechaHasta, idCategoria, idCategoria);
    }

    /** Total por categoría de los gastos Registrados y Aprobados de la lista. */
    public static Map<String, BigDecimal> totalizarPorCategoria(List<GastoOperativo> gastos) {
        Map<String, BigDecimal> t = new LinkedHashMap<>();
        for (GastoOperativo g : gastos) {
            if (g.cuentaEnUtilidad()) {
                t.merge(g.categoria, g.valor, BigDecimal::add);
            }
        }
        return t;
    }

    public boolean cuentaEnUtilidad() {
        return "Registrado".equals(estado) || "Aprobado".equals(estado);
    }

    public String getCodigo() { return codigo(idGasto); }
    public int getIdGasto() { return idGasto; }
    public String getCategoria() { return categoria; }
    public String getDescripcion() { return descripcion; }
    public BigDecimal getValor() { return valor; }
    public String getValorTexto() { return valor.setScale(0, RoundingMode.HALF_UP).toPlainString(); }
    public String getFechaGastoTexto() { return fechaGasto.format(DMY); }
    public String getMedioPago() { return medioPago; }
    public String getNumeroSoporte() { return numeroSoporte; }
    public String getEstado() { return estado; }
    public String getMotivoRechazo() { return motivoRechazo; }
    public String getUsuarioRegistra() { return usuarioRegistra; }
}
