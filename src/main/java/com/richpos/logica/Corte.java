package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Porción de pollo seleccionada y preparada para una comanda. */
public class Corte {

    /** Peso promedio de una presa, usado para expresar la existencia en kg como número de presas. */
    public static final BigDecimal PESO_PROMEDIO_PRESA_KG = new BigDecimal("0.25");

    private int idCorte;
    private int idComanda;
    private int idProducto;
    private String nombreProducto;
    private Integer idPaquete;
    private int cantidad;
    private String especificacion;
    private BigDecimal pesoKg;
    private BigDecimal temperatura;
    private String estado;

    /** Presas disponibles según el stock del producto. */
    public static int presasDisponibles(int idProducto) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            Producto p = Producto.buscar(con, idProducto);
            return p == null ? 0 : p.getStockActualKg().divide(PESO_PROMEDIO_PRESA_KG, 0, RoundingMode.FLOOR).intValue();
        }
    }

    /** Regla: la existencia del producto debe alcanzar para la cantidad de presas. */
    public static boolean verificarExistencia(int idProducto, int cantidad) throws SQLException {
        return presasDisponibles(idProducto) >= cantidad;
    }

    /** Registra los cortes de la comanda en estado Seleccionado (uno por presa). */
    public static List<Corte> seleccionarPresas(int idComanda, int idProducto, int cantidad) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            List<Corte> lista = new ArrayList<>();
            for (int i = 0; i < cantidad; i++) {
                Corte c = new Corte();
                c.idComanda = idComanda;
                c.idProducto = idProducto;
                c.cantidad = 1;
                c.estado = "Seleccionado";
                c.idCorte = Driver.ejecutar(con, "INSERT INTO corte (id_comanda, id_producto, cantidad, estado) VALUES (?, ?, 1, 'Seleccionado')", idComanda, idProducto);
                lista.add(c);
            }
            con.commit();
            return lista;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static List<Corte> consultarPorComanda(int idComanda) throws SQLException {
        return Driver.consultar("SELECT c.*, p.nombre FROM corte c JOIN producto p ON p.id_producto = c.id_producto WHERE c.id_comanda = ? ORDER BY c.id_corte", rs -> {
            Corte c = new Corte();
            c.idCorte = rs.getInt("id_corte");
            c.idComanda = rs.getInt("id_comanda");
            c.idProducto = rs.getInt("id_producto");
            c.nombreProducto = rs.getString("nombre");
            int pq = rs.getInt("id_paquete");
            c.idPaquete = rs.wasNull() ? null : pq;
            c.cantidad = rs.getInt("cantidad");
            c.especificacion = rs.getString("especificacion");
            c.pesoKg = rs.getBigDecimal("peso_kg");
            c.temperatura = rs.getBigDecimal("temperatura");
            c.estado = rs.getString("estado");
            return c;
        }, idComanda);
    }

    /** Sprint 1: registra la temperatura; conforme si está entre 0 y 4 °C. Retorna el estado resultante o null si no aplica. */
    public static String verificarCalidadTemperatura(int idCorte, BigDecimal temperatura) throws SQLException {
        boolean conforme = temperatura.compareTo(BigDecimal.ZERO) >= 0 && temperatura.compareTo(new BigDecimal("4")) <= 0;
        String estado = conforme ? "Conforme" : "No conforme";
        int n = Driver.ejecutar("UPDATE corte SET temperatura = ?, estado = ? WHERE id_corte = ? AND estado IN ('Seleccionado','Porcionado','No conforme')",
                temperatura, estado, idCorte);
        return n > 0 ? estado : null;
    }

    public int getIdCorte() { return idCorte; }
    public int getIdComanda() { return idComanda; }
    public int getIdProducto() { return idProducto; }
    public String getNombreProducto() { return nombreProducto; }
    public Integer getIdPaquete() { return idPaquete; }
    public int getCantidad() { return cantidad; }
    public String getEspecificacion() { return especificacion; }
    public BigDecimal getPesoKg() { return pesoKg; }
    public BigDecimal getTemperatura() { return temperatura; }
    public String getEstado() { return estado; }
}
