package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Aplicación de una promoción a una línea de pedido (módulo 04). Estados: Aplicada, Retirada. */
public class PromocionPedido {

    private int idAplicacion;
    private int idDetalle;
    private String codigoPromocion;
    private String nombreProducto;
    private BigDecimal descuento;

    /** Regla de HU-61: pedido Registrado, pendiente de pago y sin comanda. Retorna el mensaje de error o null si cumple. */
    public static String verificarPedidoModificable(int idPedido) throws SQLException {
        Pedido p = Pedido.buscar(idPedido);
        if (p == null || !"Registrado".equals(p.getEstado()) || !"Pendiente".equals(p.getEstadoPago()) || Comanda.verificarComandaActiva(idPedido)) {
            return "El pedido ya no admite promociones (debe estar Registrado, sin comanda y pendiente de pago).";
        }
        return null;
    }

    /** Descuento de una línea: porcentaje sobre el subtotal o diferencia con el precio especial por los kilos, redondeado al peso. */
    public static BigDecimal calcularDescuento(Promocion pr, Pedido.DetallePedido d) {
        BigDecimal desc = "Precio especial".equals(pr.getTipo())
                ? d.getPrecioKg().subtract(pr.getValor()).multiply(d.getPesoKg())
                : d.getSubtotal().multiply(pr.getValor()).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        desc = desc.setScale(0, RoundingMode.HALF_UP);
        return desc.signum() < 0 ? BigDecimal.ZERO : desc;
    }

    /**
     * Aplica la promoción activa de cada producto a las líneas que cumplen el peso mínimo y no tienen una promoción aplicada,
     * guarda el descuento en la línea y recalcula el total en una sola transacción.
     */
    public static Resultado aplicarPromociones(int idPedido, int idUsuario) throws SQLException {
        Promocion.actualizarEstadosVigencia();
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            Pedido p = Pedido.buscar(con, idPedido);
            List<PromocionPedido> aplicadas = new ArrayList<>();
            boolean teniaAplicadas = false;
            for (Pedido.DetallePedido d : p.getDetalle()) {
                Integer previa = Driver.consultarUno(con, "SELECT id_aplicacion FROM pedido_promocion WHERE id_detalle = ? AND estado = 'Aplicada'",
                        rs -> rs.getInt(1), d.getIdDetalle());
                if (previa != null) {
                    teniaAplicadas = true;
                    continue;
                }
                Promocion pr = Promocion.consultarPromocionActiva(con, d.getIdProducto());
                if (pr == null || d.getPesoKg().compareTo(pr.getPesoMinimoKg()) < 0) {
                    continue;
                }
                BigDecimal desc = calcularDescuento(pr, d);
                if (desc.signum() == 0) {
                    continue;
                }
                PromocionPedido a = new PromocionPedido();
                a.idDetalle = d.getIdDetalle();
                a.codigoPromocion = pr.getCodigo();
                a.nombreProducto = d.getNombreProducto();
                a.descuento = desc;
                a.idAplicacion = Driver.ejecutar(con, "INSERT INTO pedido_promocion (id_pedido, id_detalle, id_promocion, id_usuario, descuento, fecha, estado) "
                        + "VALUES (?, ?, ?, ?, ?, NOW(), 'Aplicada')", idPedido, d.getIdDetalle(), pr.getIdPromocion(), idUsuario, desc);
                Driver.ejecutar(con, "UPDATE detalle_pedido SET descuento = ? WHERE id_detalle = ?", desc, d.getIdDetalle());
                aplicadas.add(a);
            }
            BigDecimal total = Pedido.recalcularTotal(con, idPedido);
            con.commit();
            if (aplicadas.isEmpty()) {
                return teniaAplicadas ? Resultado.ok("El pedido ya tiene aplicadas sus promociones. Total: " + Formato.pesos(total) + ".")
                        : Resultado.error("El pedido no tiene promociones aplicables.");
            }
            StringBuilder sb = new StringBuilder("Promociones aplicadas al pedido ").append(Pedido.codigo(idPedido)).append(":");
            BigDecimal suma = BigDecimal.ZERO;
            for (PromocionPedido a : aplicadas) {
                sb.append(" ").append(a.codigoPromocion).append(" en ").append(a.nombreProducto).append(" (−").append(Formato.pesos(a.descuento)).append(");");
                suma = suma.add(a.descuento);
            }
            return Resultado.ok(sb.append(" descuento ").append(Formato.pesos(suma)).append("; nuevo total ").append(Formato.pesos(total)).append(".").toString());
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public int getIdAplicacion() { return idAplicacion; }
    public int getIdDetalle() { return idDetalle; }
    public String getCodigoPromocion() { return codigoPromocion; }
    public String getNombreProducto() { return nombreProducto; }
    public BigDecimal getDescuento() { return descuento; }
}
