package com.richpos.logica;

import com.richpos.datos.Driver;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/** Novedad reportada cuando una entrega no es exitosa. */
public class NovedadEntrega {

    private int idNovedad;
    private int idEntrega;
    private int idPedido;
    private String tipo;
    private String descripcion;
    private LocalDateTime fechaNovedad;
    private String estado;

    /** Regla: solo se registran novedades sobre entregas En ruta. */
    public static boolean verificarEntregaEnRuta(int idEntrega) throws SQLException {
        return "En ruta".equals(Driver.consultarUno("SELECT estado FROM entrega WHERE id_entrega = ?", rs -> rs.getString(1), idEntrega));
    }

    /** Guarda la novedad; la entrega queda Con novedad y el paquete En ajuste. */
    public static NovedadEntrega registrarNovedad(int idEntrega, String tipo, String descripcion) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            Entrega e = Entrega.buscar(con, idEntrega);
            NovedadEntrega n = new NovedadEntrega();
            n.idEntrega = idEntrega;
            n.tipo = tipo;
            n.descripcion = descripcion.trim();
            n.estado = "Abierta";
            n.idNovedad = Driver.ejecutar(con, "INSERT INTO novedad_entrega (id_entrega, tipo, descripcion, fecha_novedad, estado) VALUES (?, ?, ?, NOW(), 'Abierta')",
                    idEntrega, tipo, n.descripcion);
            Entrega.actualizarEstado(con, idEntrega, "Con novedad");
            Paquete.actualizarEstado(con, e.getIdPaquete(), "En ajuste");
            Domiciliario.liberarSiNoTieneRuta(con, e.getIdDomiciliario());
            con.commit();
            return n;
        } catch (SQLException ex) {
            Driver.revertir(con);
            throw ex;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    /** Novedades abiertas para que Atención al Cliente las vea en la interfaz pedidos. */
    public static List<NovedadEntrega> consultarAbiertas() throws SQLException {
        return Driver.consultar("SELECT n.*, pq.id_pedido FROM novedad_entrega n JOIN entrega e ON e.id_entrega = n.id_entrega "
                + "JOIN paquete pq ON pq.id_paquete = e.id_paquete WHERE n.estado = 'Abierta' ORDER BY n.fecha_novedad DESC", rs -> {
                    NovedadEntrega n = new NovedadEntrega();
                    n.idNovedad = rs.getInt("id_novedad");
                    n.idEntrega = rs.getInt("id_entrega");
                    n.idPedido = rs.getInt("id_pedido");
                    n.tipo = rs.getString("tipo");
                    n.descripcion = rs.getString("descripcion");
                    Timestamp t = rs.getTimestamp("fecha_novedad");
                    n.fechaNovedad = t == null ? null : t.toLocalDateTime();
                    n.estado = rs.getString("estado");
                    return n;
                });
    }

    public int getIdNovedad() { return idNovedad; }
    public int getIdEntrega() { return idEntrega; }
    public String getCodigoEntrega() { return Entrega.codigo(idEntrega); }
    public String getCodigoPedido() { return Pedido.codigo(idPedido); }
    public String getTipo() { return tipo; }
    public String getDescripcion() { return descripcion; }
    public LocalDateTime getFechaNovedad() { return fechaNovedad; }
    public String getEstado() { return estado; }
}
