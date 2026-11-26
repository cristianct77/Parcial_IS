package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Paquete empacado y rotulado que se entrega al cliente. */
public class Paquete {

    private int idPaquete;
    private int idPedido;
    private String tipoEmpaque;
    private String codigoRotulo;
    private BigDecimal valorCobrar;
    private LocalDateTime fechaEmpaque;
    private String estado;
    private String nombreCliente;
    private String telefonoCliente;
    private String direccion;
    private String metodoEntrega;
    private String estadoPago;
    private String medioPago;

    static Paquete mapear(ResultSet rs) throws SQLException {
        Paquete p = new Paquete();
        p.idPaquete = rs.getInt("id_paquete");
        p.idPedido = rs.getInt("id_pedido");
        p.tipoEmpaque = rs.getString("tipo_empaque");
        p.codigoRotulo = rs.getString("codigo_rotulo");
        p.valorCobrar = rs.getBigDecimal("valor_cobrar");
        Timestamp t = rs.getTimestamp("fecha_empaque");
        p.fechaEmpaque = t == null ? null : t.toLocalDateTime();
        p.estado = rs.getString("estado");
        p.nombreCliente = rs.getString("nombre_cliente");
        p.telefonoCliente = rs.getString("telefono_cliente");
        p.direccion = rs.getString("direccion_entrega");
        p.metodoEntrega = rs.getString("metodo_entrega");
        p.estadoPago = rs.getString("estado_pago");
        p.medioPago = rs.getString("medio_pago");
        return p;
    }

    static final String SELECT = "SELECT pq.*, cl.nombre AS nombre_cliente, cl.telefono AS telefono_cliente, p.direccion_entrega, p.metodo_entrega, "
            + "p.estado_pago, p.medio_pago FROM paquete pq JOIN pedido p ON p.id_pedido = pq.id_pedido JOIN cliente cl ON cl.id_cliente = p.id_cliente ";

    /**
     * Sprint 1: empaca y sella los cortes conformes de la comanda en preparación del pedido.
     * Los cortes pasan a Empacado y la comanda queda Lista.
     */
    public static Resultado empacarSellarProducto(int idPedido, String tipoEmpaque) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            Integer idComanda = Driver.consultarUno(con, "SELECT id_comanda FROM comanda WHERE id_pedido = ? AND estado = 'En preparación'", rs -> rs.getInt(1), idPedido);
            if (idComanda == null) {
                Driver.revertir(con);
                return Resultado.error("El pedido no tiene una comanda en preparación.");
            }
            int conformes = Driver.consultarUno(con, "SELECT COUNT(*) FROM corte WHERE id_comanda = ? AND estado = 'Conforme'", rs -> rs.getInt(1), idComanda);
            int pendientes = Driver.consultarUno(con, "SELECT COUNT(*) FROM corte WHERE id_comanda = ? AND estado IN ('Seleccionado','Porcionado','No conforme')",
                    rs -> rs.getInt(1), idComanda);
            if (conformes == 0 || pendientes > 0) {
                Driver.revertir(con);
                return Resultado.error("Solo se empacan cortes conformes: verifique la calidad y temperatura de todos los cortes.");
            }
            int id = Driver.ejecutar(con, "INSERT INTO paquete (id_pedido, tipo_empaque, valor_cobrar, fecha_empaque, estado) VALUES (?, ?, 0, NOW(), 'Empacado')",
                    idPedido, tipoEmpaque);
            Driver.ejecutar(con, "UPDATE corte SET id_paquete = ?, estado = 'Empacado' WHERE id_comanda = ? AND estado = 'Conforme'", id, idComanda);
            Comanda.marcarLista(con, idComanda);
            con.commit();
            return Resultado.ok("Producto empacado y sellado. Paquete " + id + " en estado Empacado.");
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static List<Paquete> consultarPaquetesEmpacados() throws SQLException {
        return Driver.consultar(SELECT + "WHERE pq.estado = 'Empacado' ORDER BY pq.fecha_empaque", Paquete::mapear);
    }

    public static List<Paquete> consultarEnZonaDespacho() throws SQLException {
        return Driver.consultar(SELECT + "WHERE pq.estado = 'En zona de despacho' ORDER BY pq.fecha_empaque", Paquete::mapear);
    }

    public static List<Paquete> consultarRotulados() throws SQLException {
        return Driver.consultar(SELECT + "WHERE pq.codigo_rotulo IS NOT NULL ORDER BY pq.id_paquete DESC LIMIT 15", Paquete::mapear);
    }

    /** Paquetes empacados (o posteriores) que aún no tienen salida de inventario registrada. */
    public static List<Paquete> consultarSinSalida() throws SQLException {
        return Driver.consultar(SELECT + "WHERE pq.estado <> 'En ajuste' AND NOT EXISTS (SELECT 1 FROM movimiento_inventario m "
                + "WHERE m.documento_origen = 'PAQUETE' AND m.id_referencia = pq.id_paquete) ORDER BY pq.fecha_empaque", Paquete::mapear);
    }

    public static Paquete buscar(int idPaquete) throws SQLException {
        return Driver.consultarUno(SELECT + "WHERE pq.id_paquete = ?", Paquete::mapear, idPaquete);
    }

    public static String verificarEstadoPaquete(int idPaquete) throws SQLException {
        return Driver.consultarUno("SELECT estado FROM paquete WHERE id_paquete = ?", rs -> rs.getString(1), idPaquete);
    }

    /**
     * Genera el rótulo PAQ-AAAAMMDD-NNN y copia el valor a cobrar (saldo del pedido). El paquete queda Rotulado;
     * si el pedido es a domicilio queda disponible en la zona de despacho.
     */
    public static String rotularPaquete(int idPaquete) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            Paquete p = Driver.consultarUno(con, SELECT + "WHERE pq.id_paquete = ?", Paquete::mapear, idPaquete);
            String fecha = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
            int n = Driver.consultarUno(con, "SELECT COUNT(*) FROM paquete WHERE codigo_rotulo LIKE ?", rs -> rs.getInt(1), "PAQ-" + fecha + "-%") + 1;
            String codigo = String.format("PAQ-%s-%03d", fecha, n);
            BigDecimal valor = Pedido.consultarSaldo(con, p.idPedido);
            String estado = "Domicilio".equals(p.metodoEntrega) ? "En zona de despacho" : "Rotulado";
            Driver.ejecutar(con, "UPDATE paquete SET codigo_rotulo = ?, valor_cobrar = ?, estado = ? WHERE id_paquete = ?", codigo, valor, estado, idPaquete);
            con.commit();
            return codigo;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static boolean actualizarEstado(Connection con, int idPaquete, String estado) throws SQLException {
        return Driver.ejecutar(con, "UPDATE paquete SET estado = ? WHERE id_paquete = ?", estado, idPaquete) > 0;
    }

    public int getIdPaquete() { return idPaquete; }
    public int getIdPedido() { return idPedido; }
    public String getCodigoPedido() { return Pedido.codigo(idPedido); }
    public String getTipoEmpaque() { return tipoEmpaque; }
    public String getCodigoRotulo() { return codigoRotulo; }
    public BigDecimal getValorCobrar() { return valorCobrar; }
    public LocalDateTime getFechaEmpaque() { return fechaEmpaque; }
    public String getEstado() { return estado; }
    public String getNombreCliente() { return nombreCliente; }
    public String getTelefonoCliente() { return telefonoCliente; }
    public String getDireccion() { return direccion; }
    public String getMetodoEntrega() { return metodoEntrega; }
    public String getEstadoPago() { return estadoPago; }
    public String getMedioPago() { return medioPago; }
}
