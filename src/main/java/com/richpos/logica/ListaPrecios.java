package com.richpos.logica;

import com.richpos.datos.Driver;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Lista de precios publicada con los precios vigentes y las promociones activas (módulo 04). */
public class ListaPrecios {

    private int idLista;
    private String codigo;
    private String observacion;
    private LocalDateTime fechaPublicacion;
    private String estado;
    private List<Producto> detalle = new ArrayList<>();

    /** Vista previa de la lista: productos activos con precio vigente y promoción activa. */
    public static List<Producto> generarVistaPrevia() throws SQLException {
        return Producto.consultarPreciosVigentes();
    }

    /** Regla de HU-62: todos los productos activos tienen precio vigente. Retorna el mensaje de error o null si cumple. */
    public static String verificarPreciosVigentes() throws SQLException {
        String n = Driver.consultarUno("SELECT p.nombre FROM producto p WHERE p.activo = 1 AND NOT EXISTS (SELECT 1 FROM precio_producto pp "
                + "WHERE pp.id_producto = p.id_producto AND pp.estado = 'Vigente') LIMIT 1", rs -> rs.getString(1));
        return n == null ? null : "El producto " + n + " no tiene precio vigente.";
    }

    /** Guarda la lista y su detalle en estado Publicada y deja la lista publicada anterior como Reemplazada. */
    public static ListaPrecios publicarLista(String observacion, int idUsuario) throws SQLException {
        List<Producto> previa = generarVistaPrevia();
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            String fecha = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
            int n = Driver.consultarUno(con, "SELECT COUNT(*) FROM lista_precios WHERE codigo LIKE ? FOR UPDATE", rs -> rs.getInt(1), "LP-" + fecha + "-%");
            ListaPrecios l = new ListaPrecios();
            l.codigo = String.format("LP-%s-%02d", fecha, n + 1);
            Driver.ejecutar(con, "UPDATE lista_precios SET estado = 'Reemplazada' WHERE estado = 'Publicada'");
            l.idLista = Driver.ejecutar(con, "INSERT INTO lista_precios (codigo, id_usuario, observacion, fecha_publicacion, estado) VALUES (?, ?, ?, NOW(), 'Publicada')",
                    l.codigo, idUsuario, observacion == null || observacion.isBlank() ? null : observacion.trim());
            for (Producto p : previa) {
                Promocion pr = p.getPromocion();
                Driver.ejecutar(con, "INSERT INTO detalle_lista_precios (id_lista, id_producto, precio_kg, id_promocion, texto_promocion) VALUES (?, ?, ?, ?, ?)",
                        l.idLista, p.getIdProducto(), p.getPrecioKg(), pr == null ? null : pr.getIdPromocion(), pr == null ? null : pr.getCondicion());
            }
            con.commit();
            l.estado = "Publicada";
            l.detalle = previa;
            return l;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    /** Última lista publicada, o null. */
    public static ListaPrecios consultarListaPublicada() throws SQLException {
        return Driver.consultarUno("SELECT * FROM lista_precios WHERE estado = 'Publicada' ORDER BY id_lista DESC LIMIT 1", rs -> {
            ListaPrecios l = new ListaPrecios();
            l.idLista = rs.getInt("id_lista");
            l.codigo = rs.getString("codigo");
            l.observacion = rs.getString("observacion");
            Timestamp t = rs.getTimestamp("fecha_publicacion");
            l.fechaPublicacion = t.toLocalDateTime();
            l.estado = rs.getString("estado");
            return l;
        });
    }

    public int getIdLista() { return idLista; }
    public String getCodigo() { return codigo; }
    public String getObservacion() { return observacion; }
    public String getFechaPublicacionTexto() { return fechaPublicacion == null ? "" : fechaPublicacion.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")); }
    public String getEstado() { return estado; }
    public List<Producto> getDetalle() { return detalle; }
}
