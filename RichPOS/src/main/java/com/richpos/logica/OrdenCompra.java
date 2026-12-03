package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Orden de compra a un proveedor. */
public class OrdenCompra {

    private int idOrden;
    private int idProveedor;
    private String razonSocial;
    private BigDecimal valorTotal;
    private String estado;

    private static OrdenCompra mapear(ResultSet rs) throws SQLException {
        OrdenCompra o = new OrdenCompra();
        o.idOrden = rs.getInt("id_orden");
        o.idProveedor = rs.getInt("id_proveedor");
        o.razonSocial = rs.getString("razon_social");
        o.valorTotal = rs.getBigDecimal("valor_total");
        o.estado = rs.getString("estado");
        return o;
    }

    private static final String SELECT = "SELECT o.*, p.razon_social FROM orden_compra o JOIN proveedor p ON p.id_proveedor = o.id_proveedor ";

    public static String codigo(int id) {
        return String.format("OC-%04d", id);
    }

    /** Sprint 1: genera la orden en estado Generada. */
    public static int generarOrden(int idProveedor, BigDecimal valorTotal) throws SQLException {
        return Driver.ejecutar("INSERT INTO orden_compra (id_proveedor, valor_total, estado) VALUES (?, ?, 'Generada')", idProveedor, valorTotal);
    }

    /** Sprint 1: aprueba una orden Generada. */
    public static boolean aprobarOrden(int idOrden) throws SQLException {
        return Driver.ejecutar("UPDATE orden_compra SET estado = 'Aprobada' WHERE id_orden = ? AND estado = 'Generada'", idOrden) > 0;
    }

    public static List<OrdenCompra> consultarGeneradas() throws SQLException {
        return Driver.consultar(SELECT + "WHERE o.estado = 'Generada' ORDER BY o.id_orden", OrdenCompra::mapear);
    }

    public static List<OrdenCompra> consultarOrdenesPorRecibir() throws SQLException {
        return Driver.consultar(SELECT + "WHERE o.estado IN ('Enviada','Aprobada') ORDER BY o.id_orden", OrdenCompra::mapear);
    }

    public static List<OrdenCompra> consultarRecientes() throws SQLException {
        return Driver.consultar(SELECT + "ORDER BY o.id_orden DESC LIMIT 15", OrdenCompra::mapear);
    }

    public static boolean actualizarEstado(Connection con, int idOrden, String estado) throws SQLException {
        return Driver.ejecutar(con, "UPDATE orden_compra SET estado = ? WHERE id_orden = ?", estado, idOrden) > 0;
    }

    public int getIdOrden() { return idOrden; }
    public String getCodigo() { return codigo(idOrden); }
    public int getIdProveedor() { return idProveedor; }
    public String getRazonSocial() { return razonSocial; }
    public BigDecimal getValorTotal() { return valorTotal; }
    public String getEstado() { return estado; }
}
