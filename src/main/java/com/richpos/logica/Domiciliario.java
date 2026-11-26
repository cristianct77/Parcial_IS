package com.richpos.logica;

import com.richpos.datos.Driver;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Domiciliario del negocio. */
public class Domiciliario {

    private int idDomiciliario;
    private int idUsuario;
    private String documento;
    private String nombres;
    private String telefono;
    private String tipoVehiculo;
    private String placa;
    private String estado;
    private int entregasActivas;

    public Domiciliario() {
    }

    public Domiciliario(String documento, String nombres, String telefono, String tipoVehiculo, String placa) {
        this.documento = documento;
        this.nombres = nombres;
        this.telefono = telefono;
        this.tipoVehiculo = tipoVehiculo;
        this.placa = placa == null || placa.isBlank() ? null : placa.trim().toUpperCase();
    }

    private static Domiciliario mapear(ResultSet rs) throws SQLException {
        Domiciliario d = new Domiciliario();
        d.idDomiciliario = rs.getInt("id_domiciliario");
        d.idUsuario = rs.getInt("id_usuario");
        d.documento = rs.getString("documento");
        d.nombres = rs.getString("nombres");
        d.telefono = rs.getString("telefono");
        d.tipoVehiculo = rs.getString("tipo_vehiculo");
        d.placa = rs.getString("placa");
        d.estado = rs.getString("estado");
        d.entregasActivas = rs.getInt("entregas_activas");
        return d;
    }

    private static final String SELECT = "SELECT d.*, (SELECT COUNT(*) FROM entrega e WHERE e.id_domiciliario = d.id_domiciliario "
            + "AND e.estado IN ('Asignada','En ruta')) AS entregas_activas FROM domiciliario d ";

    public static String codigo(int id) {
        return String.format("DOM-%02d", id);
    }

    /** Regla: el documento no debe estar registrado. Retorna true si está disponible. */
    public static boolean verificarDocumento(String documento) throws SQLException {
        return Driver.consultarUno("SELECT id_domiciliario FROM domiciliario WHERE documento = ?", rs -> rs.getInt(1), documento) == null
                && !Usuario.existeNombre(documento);
    }

    /** Registra el domiciliario en estado Disponible y le crea su usuario con rol Domiciliario. */
    public static boolean registrarDomiciliario(Domiciliario d) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            int idUsuario = Usuario.crearUsuario(con, d.documento, Rol.DOMICILIARIO);
            d.idDomiciliario = Driver.ejecutar(con, "INSERT INTO domiciliario (id_usuario, documento, nombres, telefono, tipo_vehiculo, placa, estado, fecha_registro) "
                    + "VALUES (?, ?, ?, ?, ?, ?, 'Disponible', NOW())", idUsuario, d.documento, d.nombres.trim(), d.telefono, d.tipoVehiculo, d.placa);
            d.idUsuario = idUsuario;
            d.estado = "Disponible";
            con.commit();
            return true;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public static List<Domiciliario> consultarTodos() throws SQLException {
        return Driver.consultar(SELECT + "ORDER BY d.id_domiciliario", Domiciliario::mapear);
    }

    public static List<Domiciliario> consultarDisponibles() throws SQLException {
        return Driver.consultar(SELECT + "WHERE d.estado = 'Disponible' ORDER BY d.id_domiciliario", Domiciliario::mapear);
    }

    public static Domiciliario buscarPorUsuario(int idUsuario) {
        try {
            return Driver.consultarUno(SELECT + "WHERE d.id_usuario = ?", Domiciliario::mapear, idUsuario);
        } catch (SQLException e) {
            return null;
        }
    }

    public static boolean cambiarEstado(Connection con, int idDomiciliario, String estado) throws SQLException {
        return Driver.ejecutar(con, "UPDATE domiciliario SET estado = ? WHERE id_domiciliario = ?", estado, idDomiciliario) > 0;
    }

    /** Vuelve a Disponible al domiciliario si ya no tiene entregas en ruta. */
    static void liberarSiNoTieneRuta(Connection con, int idDomiciliario) throws SQLException {
        int enRuta = Driver.consultarUno(con, "SELECT COUNT(*) FROM entrega WHERE id_domiciliario = ? AND estado = 'En ruta'", rs -> rs.getInt(1), idDomiciliario);
        if (enRuta == 0) {
            Driver.ejecutar(con, "UPDATE domiciliario SET estado = 'Disponible' WHERE id_domiciliario = ? AND estado = 'En ruta'", idDomiciliario);
        }
    }

    public int getIdDomiciliario() { return idDomiciliario; }
    public String getCodigo() { return codigo(idDomiciliario); }
    public int getIdUsuario() { return idUsuario; }
    public String getDocumento() { return documento; }
    public String getNombres() { return nombres; }
    public String getTelefono() { return telefono; }
    public String getTipoVehiculo() { return tipoVehiculo; }
    public String getPlaca() { return placa; }
    public String getEstado() { return estado; }
    public int getEntregasActivas() { return entregasActivas; }
}
