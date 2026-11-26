package com.richpos.datos;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Clase de acceso a datos. Es la única clase que abre conexiones con RichPOS BD.
 */
public class Driver {

    private static String url;
    private static String usuario;
    private static String contrasena;

    static {
        Properties p = new Properties();
        try (InputStream in = Driver.class.getClassLoader().getResourceAsStream("richpos.properties")) {
            if (in != null) {
                p.load(in);
            }
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (Exception e) {
            throw new IllegalStateException("No fue posible cargar la configuración de la base de datos", e);
        }
        url = p.getProperty("db.url", "jdbc:mysql://localhost:3306/richpos");
        usuario = p.getProperty("db.usuario", "root");
        contrasena = p.getProperty("db.contrasena", "");
    }

    private Driver() {
    }

    /** Establece y entrega una conexión con la base de datos. */
    public static Connection solicitarConexion() throws SQLException {
        return DriverManager.getConnection(url, usuario, contrasena);
    }

    /** Cierra la conexión sin propagar errores. */
    public static void cerrarConexion(Connection con) {
        if (con != null) {
            try {
                con.close();
            } catch (SQLException ignored) {
                // la conexión ya estaba cerrada
            }
        }
    }

    /** Revierte una transacción sin propagar errores. */
    public static void revertir(Connection con) {
        if (con != null) {
            try {
                con.rollback();
            } catch (SQLException ignored) {
                // no hay transacción abierta
            }
        }
    }

    /** Convierte una fila del resultado en un objeto. */
    public interface Mapeador<T> {
        T mapear(ResultSet rs) throws SQLException;
    }

    private static void parametros(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
    }

    /** Ejecuta una consulta con una conexión nueva. */
    public static <T> List<T> consultar(String sql, Mapeador<T> m, Object... params) throws SQLException {
        try (Connection con = solicitarConexion()) {
            return consultar(con, sql, m, params);
        }
    }

    /** Ejecuta una consulta dentro de una conexión (transacción) existente. */
    public static <T> List<T> consultar(Connection con, String sql, Mapeador<T> m, Object... params) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            parametros(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(m.mapear(rs));
                }
                return lista;
            }
        }
    }

    public static <T> T consultarUno(String sql, Mapeador<T> m, Object... params) throws SQLException {
        List<T> l = consultar(sql, m, params);
        return l.isEmpty() ? null : l.get(0);
    }

    public static <T> T consultarUno(Connection con, String sql, Mapeador<T> m, Object... params) throws SQLException {
        List<T> l = consultar(con, sql, m, params);
        return l.isEmpty() ? null : l.get(0);
    }

    /** Ejecuta INSERT, UPDATE o DELETE dentro de una conexión; retorna la llave generada o el número de filas. */
    public static int ejecutar(Connection con, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            parametros(ps, params);
            int filas = ps.executeUpdate();
            if (sql.trim().toUpperCase().startsWith("INSERT")) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        return rs.getInt(1);
                    }
                }
            }
            return filas;
        }
    }

    /** Ejecuta una sentencia con una conexión nueva. */
    public static int ejecutar(String sql, Object... params) throws SQLException {
        try (Connection con = solicitarConexion()) {
            return ejecutar(con, sql, params);
        }
    }
}
