package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;

/** Pago total o parcial de una factura de proveedor (módulo 05). */
public class PagoProveedor {

    /** Regla de HU-90: la factura se puede pagar y el valor no supera su saldo. Retorna el mensaje de error o null si cumple. */
    public static String verificarSaldoFactura(int idFactura, BigDecimal valor) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            Factura f = Factura.buscar(con, idFactura);
            if (f == null || (!"Conciliada".equals(f.getEstado()) && !"Archivada".equals(f.getEstado()))) {
                return "Solo se pagan facturas conciliadas.";
            }
            if (valor.compareTo(f.getSaldo()) > 0) {
                return "El valor supera el saldo de " + Formato.pesos(f.getSaldo()) + ".";
            }
            return null;
        }
    }

    /** Guarda el pago y actualiza el valor pagado y el estado de pago de la factura en una sola transacción. */
    public static Resultado registrarPago(int idFactura, BigDecimal valor, String medioPago, String comprobante, int idUsuario) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            Integer idCaja = null;
            if ("Efectivo".equals(medioPago)) {
                idCaja = CajaDiaria.consultarCajaAbierta(con, LocalDate.now());
                if (idCaja == null) {
                    Driver.revertir(con);
                    return Resultado.error("No hay caja abierta para registrar un pago en efectivo.");
                }
            }
            Factura f = Factura.buscar(con, idFactura);
            if (f == null || valor.compareTo(f.getSaldo()) > 0) {
                Driver.revertir(con);
                return Resultado.error("El valor supera el saldo de la factura.");
            }
            Driver.ejecutar(con, "INSERT INTO pago_proveedor (id_factura, id_usuario, id_caja, valor, medio_pago, comprobante, fecha_pago) VALUES (?, ?, ?, ?, ?, ?, NOW())",
                    idFactura, idUsuario, idCaja, valor, medioPago, comprobante == null || comprobante.isBlank() ? null : comprobante.trim());
            Factura.actualizarSaldo(con, idFactura, valor);
            Factura nueva = Factura.buscar(con, idFactura);
            con.commit();
            return Resultado.ok("Pago registrado a la factura " + nueva.getNumero() + ". Estado: " + nueva.getEstadoPago() + "; saldo "
                    + Formato.pesos(nueva.getSaldo()) + ".");
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }
}
