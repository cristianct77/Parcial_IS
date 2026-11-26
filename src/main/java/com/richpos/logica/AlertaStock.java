package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/** Alerta generada cuando el stock de un producto queda por debajo del mínimo. */
public class AlertaStock {

    private int idAlerta;
    private int idProducto;
    private String nombreProducto;
    private BigDecimal stockDetectado;
    private BigDecimal stockMinimo;
    private BigDecimal cantidadSugerida;
    private String estado;
    private LocalDateTime fechaGeneracion;

    /**
     * Evalúa el stock del producto: si está por debajo del mínimo y no hay alerta abierta, la genera;
     * si volvió a superar el mínimo, cierra las alertas abiertas. Se ejecuta dentro de la transacción del movimiento.
     */
    public static AlertaStock evaluarAlerta(Connection con, int idProducto) throws SQLException {
        Producto p = Producto.buscar(con, idProducto);
        if (p == null) {
            return null;
        }
        if (p.getStockActualKg().compareTo(p.getStockMinimoKg()) < 0) {
            Integer abierta = Driver.consultarUno(con, "SELECT id_alerta FROM alerta_stock WHERE id_producto = ? AND estado IN ('Activa','Atendida')",
                    rs -> rs.getInt(1), idProducto);
            if (abierta == null) {
                AlertaStock a = new AlertaStock();
                a.idProducto = idProducto;
                a.stockDetectado = p.getStockActualKg();
                a.stockMinimo = p.getStockMinimoKg();
                a.cantidadSugerida = a.calcularCantidadSugerida();
                a.estado = "Activa";
                a.idAlerta = Driver.ejecutar(con, "INSERT INTO alerta_stock (id_producto, stock_detectado, stock_minimo, cantidad_sugerida, estado, fecha_generacion) "
                        + "VALUES (?, ?, ?, ?, 'Activa', NOW())", idProducto, a.stockDetectado, a.stockMinimo, a.cantidadSugerida);
                return a;
            }
        } else {
            cerrarAlerta(con, idProducto);
        }
        return null;
    }

    /** Cierra las alertas abiertas del producto. */
    public static boolean cerrarAlerta(Connection con, int idProducto) throws SQLException {
        return Driver.ejecutar(con, "UPDATE alerta_stock SET estado = 'Cerrada', fecha_cierre = NOW() WHERE id_producto = ? AND estado IN ('Activa','Atendida')",
                idProducto) > 0;
    }

    public static List<AlertaStock> consultarAlertasActivas() throws SQLException {
        return Driver.consultar("SELECT a.*, p.nombre FROM alerta_stock a JOIN producto p ON p.id_producto = a.id_producto "
                + "WHERE a.estado = 'Activa' ORDER BY a.fecha_generacion", rs -> {
                    AlertaStock a = new AlertaStock();
                    a.idAlerta = rs.getInt("id_alerta");
                    a.idProducto = rs.getInt("id_producto");
                    a.nombreProducto = rs.getString("nombre");
                    a.stockDetectado = rs.getBigDecimal("stock_detectado");
                    a.stockMinimo = rs.getBigDecimal("stock_minimo");
                    a.cantidadSugerida = rs.getBigDecimal("cantidad_sugerida");
                    a.estado = rs.getString("estado");
                    Timestamp t = rs.getTimestamp("fecha_generacion");
                    a.fechaGeneracion = t == null ? null : t.toLocalDateTime();
                    return a;
                });
    }

    /** Cantidad sugerida = (2 × mínimo) − stock. */
    public BigDecimal calcularCantidadSugerida() {
        return stockMinimo.multiply(new BigDecimal("2")).subtract(stockDetectado);
    }

    public int getIdAlerta() { return idAlerta; }
    public int getIdProducto() { return idProducto; }
    public String getNombreProducto() { return nombreProducto; }
    public BigDecimal getStockDetectado() { return stockDetectado; }
    public BigDecimal getStockMinimo() { return stockMinimo; }
    public BigDecimal getCantidadSugerida() { return cantidadSugerida; }
    public String getEstado() { return estado; }
    public LocalDateTime getFechaGeneracion() { return fechaGeneracion; }
}
