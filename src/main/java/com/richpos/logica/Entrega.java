package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/** Asignación de un paquete a un domiciliario. */
public class Entrega {

    public static final int CUPO_MAXIMO = 4;

    private int idEntrega;
    private int idPaquete;
    private int idDomiciliario;
    private int idPedido;
    private String codigoRotulo;
    private String nombreCliente;
    private String telefonoCliente;
    private String direccion;
    private String estadoPago;
    private String medioPago;
    private BigDecimal valorCobrar;
    private LocalDateTime fechaAsignacion;
    private LocalDateTime horaSalida;
    private int intento;
    private String estado;

    private static Entrega mapear(ResultSet rs) throws SQLException {
        Entrega e = new Entrega();
        e.idEntrega = rs.getInt("id_entrega");
        e.idPaquete = rs.getInt("id_paquete");
        e.idDomiciliario = rs.getInt("id_domiciliario");
        e.idPedido = rs.getInt("id_pedido");
        e.codigoRotulo = rs.getString("codigo_rotulo");
        e.nombreCliente = rs.getString("nombre_cliente");
        e.telefonoCliente = rs.getString("telefono_cliente");
        e.direccion = rs.getString("direccion_entrega");
        e.estadoPago = rs.getString("estado_pago");
        e.medioPago = rs.getString("medio_pago");
        e.valorCobrar = rs.getBigDecimal("valor_cobrar");
        Timestamp t = rs.getTimestamp("fecha_asignacion");
        e.fechaAsignacion = t == null ? null : t.toLocalDateTime();
        t = rs.getTimestamp("hora_salida");
        e.horaSalida = t == null ? null : t.toLocalDateTime();
        e.intento = rs.getInt("intento");
        e.estado = rs.getString("estado");
        return e;
    }

    private static final String SELECT = "SELECT e.*, pq.id_pedido, pq.codigo_rotulo, pq.valor_cobrar, cl.nombre AS nombre_cliente, cl.telefono AS telefono_cliente, "
            + "p.direccion_entrega, p.estado_pago, p.medio_pago FROM entrega e JOIN paquete pq ON pq.id_paquete = e.id_paquete "
            + "JOIN pedido p ON p.id_pedido = pq.id_pedido JOIN cliente cl ON cl.id_cliente = p.id_cliente ";

    public static String codigo(int id) {
        return String.format("ENT-%04d", id);
    }

    /** Regla: domiciliario Disponible con menos de 4 entregas activas. */
    public static boolean verificarCupoDomiciliario(int idDomiciliario) throws SQLException {
        Integer activas = Driver.consultarUno("SELECT COUNT(*) FROM entrega e JOIN domiciliario d ON d.id_domiciliario = e.id_domiciliario "
                + "WHERE e.id_domiciliario = ? AND e.estado IN ('Asignada','En ruta')", rs -> rs.getInt(1), idDomiciliario);
        String estado = Driver.consultarUno("SELECT estado FROM domiciliario WHERE id_domiciliario = ?", rs -> rs.getString(1), idDomiciliario);
        return "Disponible".equals(estado) && activas != null && activas < CUPO_MAXIMO;
    }

    /** Crea la entrega Asignada y deja el paquete Asignado (una sola transacción). Retorna null si el paquete no está en zona de despacho. */
    public static Entrega asignarDomiciliario(int idPaquete, int idDomiciliario, int idUsuario) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            String estadoPaquete = Driver.consultarUno(con, "SELECT estado FROM paquete WHERE id_paquete = ? FOR UPDATE", rs -> rs.getString(1), idPaquete);
            if (!"En zona de despacho".equals(estadoPaquete)) {
                Driver.revertir(con);
                return null;
            }
            int intento = Driver.consultarUno(con, "SELECT COUNT(*) FROM entrega WHERE id_paquete = ?", rs -> rs.getInt(1), idPaquete) + 1;
            int id = Driver.ejecutar(con, "INSERT INTO entrega (id_paquete, id_domiciliario, id_usuario_asigna, fecha_asignacion, intento, estado) "
                    + "VALUES (?, ?, ?, NOW(), ?, 'Asignada')", idPaquete, idDomiciliario, idUsuario, intento);
            Paquete.actualizarEstado(con, idPaquete, "Asignado");
            con.commit();
            Entrega e = new Entrega();
            e.idEntrega = id;
            e.idPaquete = idPaquete;
            e.idDomiciliario = idDomiciliario;
            e.estado = "Asignada";
            return e;
        } catch (SQLException ex) {
            Driver.revertir(con);
            throw ex;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static List<Entrega> consultarEntregasAsignadas(int idDomiciliario) throws SQLException {
        return Driver.consultar(SELECT + "WHERE e.id_domiciliario = ? AND e.estado IN ('Asignada','En ruta') ORDER BY e.fecha_asignacion",
                Entrega::mapear, idDomiciliario);
    }

    public static Entrega buscar(Connection con, int idEntrega) throws SQLException {
        return Driver.consultarUno(con, SELECT + "WHERE e.id_entrega = ?", Entrega::mapear, idEntrega);
    }

    /** Estado de la entrega si pertenece al domiciliario; null en otro caso. */
    public static String verificarEstadoEntrega(int idEntrega, int idDomiciliario) throws SQLException {
        return Driver.consultarUno("SELECT estado FROM entrega WHERE id_entrega = ? AND id_domiciliario = ?", rs -> rs.getString(1), idEntrega, idDomiciliario);
    }

    /** La entrega pasa a En ruta con hora de salida; el pedido a Despachado, el paquete a Despachado y el domiciliario a En ruta. */
    public static boolean despacharPedido(int idEntrega) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            Entrega e = buscar(con, idEntrega);
            int n = Driver.ejecutar(con, "UPDATE entrega SET estado = 'En ruta', hora_salida = NOW() WHERE id_entrega = ? AND estado = 'Asignada'", idEntrega);
            if (n == 0) {
                Driver.revertir(con);
                return false;
            }
            Pedido.actualizarEstado(con, e.idPedido, "Despachado");
            Paquete.actualizarEstado(con, e.idPaquete, "Despachado");
            Domiciliario.cambiarEstado(con, e.idDomiciliario, "En ruta");
            con.commit();
            return true;
        } catch (SQLException ex) {
            Driver.revertir(con);
            throw ex;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    /** Sprint 1: registra la entrega exitosa. El pedido debe estar pagado. */
    public static Resultado entregarPedido(int idEntrega) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            Entrega e = buscar(con, idEntrega);
            if (e == null || !"En ruta".equals(e.estado)) {
                Driver.revertir(con);
                return Resultado.error("Solo se entregan pedidos en ruta.");
            }
            if (!"Pagado".equals(e.estadoPago)) {
                Driver.revertir(con);
                return Resultado.error("El pedido tiene pago pendiente: registre primero el cobro contra entrega.");
            }
            Driver.ejecutar(con, "UPDATE entrega SET estado = 'Entregada', hora_entrega = NOW() WHERE id_entrega = ?", idEntrega);
            Pedido.actualizarEstado(con, e.idPedido, "Entregado");
            Paquete.actualizarEstado(con, e.idPaquete, "Entregado");
            Domiciliario.liberarSiNoTieneRuta(con, e.idDomiciliario);
            con.commit();
            return Resultado.ok("Pedido " + Pedido.codigo(e.idPedido) + " entregado.");
        } catch (SQLException ex) {
            Driver.revertir(con);
            throw ex;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static boolean actualizarEstado(Connection con, int idEntrega, String estado) throws SQLException {
        return Driver.ejecutar(con, "UPDATE entrega SET estado = ? WHERE id_entrega = ?", estado, idEntrega) > 0;
    }

    public int getIdEntrega() { return idEntrega; }
    public String getCodigo() { return codigo(idEntrega); }
    public int getIdPaquete() { return idPaquete; }
    public int getIdDomiciliario() { return idDomiciliario; }
    public int getIdPedido() { return idPedido; }
    public String getCodigoPedido() { return Pedido.codigo(idPedido); }
    public String getCodigoRotulo() { return codigoRotulo; }
    public String getNombreCliente() { return nombreCliente; }
    public String getTelefonoCliente() { return telefonoCliente; }
    public String getDireccion() { return direccion; }
    public String getEstadoPago() { return estadoPago; }
    public String getMedioPago() { return medioPago; }
    public BigDecimal getValorCobrar() { return valorCobrar; }
    public LocalDateTime getFechaAsignacion() { return fechaAsignacion; }
    public LocalDateTime getHoraSalida() { return horaSalida; }
    public int getIntento() { return intento; }
    public String getEstado() { return estado; }
}
