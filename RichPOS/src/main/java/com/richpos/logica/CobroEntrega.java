package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;

/** Cobro contra entrega registrado por el domiciliario. */
public class CobroEntrega {

    private int idCobro;
    private int idEntrega;
    private String medioPago;
    private BigDecimal valorSaldo;
    private BigDecimal valorRecibido;
    private BigDecimal cambio;
    private String comprobante;

    /**
     * Regla: el pedido debe estar pendiente, sin cobro previo, y el valor debe cubrir el saldo
     * (igual al saldo en transferencia; igual o mayor en efectivo). Retorna el mensaje de error o null si cumple.
     */
    public static String verificarSaldo(int idEntrega, String medioPago, BigDecimal valorRecibido) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            Entrega e = Entrega.buscar(con, idEntrega);
            if (e == null || !"En ruta".equals(e.getEstado())) {
                return "Solo se cobran entregas en ruta.";
            }
            if ("Pagado".equals(e.getEstadoPago())) {
                return "El pedido ya está pagado.";
            }
            if (Driver.consultarUno(con, "SELECT id_cobro FROM cobro_entrega WHERE id_entrega = ?", rs -> rs.getInt(1), idEntrega) != null) {
                return "La entrega ya tiene un cobro registrado.";
            }
            BigDecimal saldo = Pedido.consultarSaldo(con, e.getIdPedido());
            if (valorRecibido.compareTo(saldo) < 0) {
                return "El valor no cubre el saldo pendiente ($" + saldo.toBigInteger() + ").";
            }
            if ("Transferencia".equals(medioPago) && valorRecibido.compareTo(saldo) != 0) {
                return "En transferencia el valor debe ser igual al saldo ($" + saldo.toBigInteger() + ").";
            }
            return null;
        }
    }

    public static BigDecimal calcularCambio(BigDecimal valorRecibido, BigDecimal saldo) {
        return valorRecibido.subtract(saldo).max(BigDecimal.ZERO);
    }

    /** Guarda el cobro y deja el pedido Pagado (una sola transacción). */
    public static CobroEntrega registrarCobro(int idEntrega, String medioPago, BigDecimal valorRecibido, String comprobante) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            Entrega e = Entrega.buscar(con, idEntrega);
            CobroEntrega c = new CobroEntrega();
            c.idEntrega = idEntrega;
            c.medioPago = medioPago;
            c.valorSaldo = Pedido.consultarSaldo(con, e.getIdPedido());
            c.valorRecibido = valorRecibido;
            c.cambio = "Efectivo".equals(medioPago) ? calcularCambio(valorRecibido, c.valorSaldo) : BigDecimal.ZERO;
            c.comprobante = "Transferencia".equals(medioPago) ? comprobante.trim() : null;
            c.idCobro = Driver.ejecutar(con, "INSERT INTO cobro_entrega (id_entrega, medio_pago, valor_saldo, valor_recibido, cambio, comprobante, fecha_cobro, liquidado) "
                    + "VALUES (?, ?, ?, ?, ?, ?, NOW(), 0)", idEntrega, medioPago, c.valorSaldo, valorRecibido, c.cambio, c.comprobante);
            Pedido.actualizarEstadoPago(con, e.getIdPedido(), "Pagado");
            con.commit();
            return c;
        } catch (SQLException ex) {
            Driver.revertir(con);
            throw ex;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public int getIdCobro() { return idCobro; }
    public int getIdEntrega() { return idEntrega; }
    public String getMedioPago() { return medioPago; }
    public BigDecimal getValorSaldo() { return valorSaldo; }
    public BigDecimal getValorRecibido() { return valorRecibido; }
    public BigDecimal getCambio() { return cambio; }
    public String getComprobante() { return comprobante; }
}
