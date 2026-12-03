package com.richpos.logica;

import com.richpos.datos.Driver;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Orden interna de preparación generada a partir de un pedido. */
public class Comanda {

    private int idComanda;
    private String consecutivo;
    private int idPedido;
    private String nombreCliente;
    private LocalDateTime fechaGeneracion;
    private LocalDateTime horaInicio;
    private String responsable;
    private String estado;
    private List<Pedido.DetallePedido> detalle;

    private static Comanda mapear(ResultSet rs) throws SQLException {
        Comanda c = new Comanda();
        c.idComanda = rs.getInt("id_comanda");
        c.consecutivo = rs.getString("consecutivo");
        c.idPedido = rs.getInt("id_pedido");
        c.nombreCliente = rs.getString("nombre_cliente");
        Timestamp t = rs.getTimestamp("fecha_generacion");
        c.fechaGeneracion = t == null ? null : t.toLocalDateTime();
        t = rs.getTimestamp("hora_inicio");
        c.horaInicio = t == null ? null : t.toLocalDateTime();
        c.responsable = rs.getString("responsable");
        c.estado = rs.getString("estado");
        return c;
    }

    private static final String SELECT = "SELECT co.*, cl.nombre AS nombre_cliente, u.nombre_usuario AS responsable FROM comanda co "
            + "JOIN pedido p ON p.id_pedido = co.id_pedido JOIN cliente cl ON cl.id_cliente = p.id_cliente "
            + "LEFT JOIN usuario u ON u.id_usuario = co.id_usuario_prepara ";

    /** Regla: el pedido no puede tener una comanda activa (Generada o En preparación). Retorna true si ya tiene una. */
    public static boolean verificarComandaActiva(int idPedido) throws SQLException {
        return Driver.consultarUno("SELECT id_comanda FROM comanda WHERE id_pedido = ? AND estado IN ('Generada','En preparación')",
                rs -> rs.getInt(1), idPedido) != null;
    }

    /** Genera la comanda con consecutivo COM-AAAAMMDD-NNN y deja el pedido En preparación (una sola transacción). */
    public static Comanda generarComanda(int idPedido, int idUsuario) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            String fecha = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
            int n = Driver.consultarUno(con, "SELECT COUNT(*) FROM comanda WHERE consecutivo LIKE ?", rs -> rs.getInt(1), "COM-" + fecha + "-%") + 1;
            String consecutivo = String.format("COM-%s-%03d", fecha, n);
            int id = Driver.ejecutar(con, "INSERT INTO comanda (consecutivo, id_pedido, id_usuario_genera, fecha_generacion, estado) VALUES (?, ?, ?, NOW(), 'Generada')",
                    consecutivo, idPedido, idUsuario);
            Pedido.actualizarEstado(con, idPedido, "En preparación");
            con.commit();
            Comanda c = new Comanda();
            c.idComanda = id;
            c.consecutivo = consecutivo;
            c.idPedido = idPedido;
            c.estado = "Generada";
            return c;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static List<Comanda> consultarComandasGeneradas() throws SQLException {
        return Driver.consultar(SELECT + "WHERE co.estado = 'Generada' ORDER BY co.fecha_generacion", Comanda::mapear);
    }

    public static List<Comanda> consultarEnPreparacion() throws SQLException {
        List<Comanda> l = Driver.consultar(SELECT + "WHERE co.estado = 'En preparación' ORDER BY co.hora_inicio", Comanda::mapear);
        try (Connection con = Driver.solicitarConexion()) {
            for (Comanda c : l) {
                c.detalle = Pedido.buscar(con, c.idPedido).getDetalle();
            }
        }
        return l;
    }

    public static String verificarEstadoComanda(int idComanda) throws SQLException {
        return Driver.consultarUno("SELECT estado FROM comanda WHERE id_comanda = ?", rs -> rs.getString(1), idComanda);
    }

    /** Registra el responsable y la hora de inicio; solo si la comanda sigue en estado Generada. */
    public static boolean recibirComanda(int idComanda, int idUsuario) throws SQLException {
        return Driver.ejecutar("UPDATE comanda SET id_usuario_prepara = ?, hora_inicio = NOW(), estado = 'En preparación' "
                + "WHERE id_comanda = ? AND estado = 'Generada'", idUsuario, idComanda) > 0;
    }

    /** La comanda queda Lista cuando sus cortes conformes se empacan. */
    public static boolean marcarLista(Connection con, int idComanda) throws SQLException {
        return Driver.ejecutar(con, "UPDATE comanda SET estado = 'Lista' WHERE id_comanda = ?", idComanda) > 0;
    }

    public int getIdComanda() { return idComanda; }
    public String getConsecutivo() { return consecutivo; }
    public int getIdPedido() { return idPedido; }
    public String getCodigoPedido() { return Pedido.codigo(idPedido); }
    public String getNombreCliente() { return nombreCliente; }
    public LocalDateTime getFechaGeneracion() { return fechaGeneracion; }
    public LocalDateTime getHoraInicio() { return horaInicio; }
    public String getResponsable() { return responsable; }
    public String getEstado() { return estado; }
    public List<Pedido.DetallePedido> getDetalle() { return detalle; }
}
