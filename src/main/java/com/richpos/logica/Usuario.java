package com.richpos.logica;

import com.richpos.datos.Driver;
import java.sql.Connection;
import java.sql.SQLException;
import org.mindrot.jbcrypt.BCrypt;

/** Usuario del sistema. */
public class Usuario {

    private int idUsuario;
    private String nombreUsuario;
    private String contrasenaHash;
    private String rol;
    private boolean activo;

    private static Usuario mapear(java.sql.ResultSet rs) throws SQLException {
        Usuario u = new Usuario();
        u.idUsuario = rs.getInt("id_usuario");
        u.nombreUsuario = rs.getString("nombre_usuario");
        u.contrasenaHash = rs.getString("contrasena_hash");
        u.rol = rs.getString("rol");
        u.activo = rs.getBoolean("activo");
        return u;
    }

    /** Verifica usuario y contraseña; retorna el usuario autenticado o null. */
    public static Usuario iniciarSesion(String nombreUsuario, String contrasena) throws SQLException {
        Usuario u = Driver.consultarUno("SELECT * FROM usuario WHERE nombre_usuario = ? AND activo = 1", Usuario::mapear, nombreUsuario);
        if (u == null || contrasena == null || !BCrypt.checkpw(contrasena, u.contrasenaHash)) {
            return null;
        }
        return u;
    }

    /** Crea el usuario de un domiciliario: el nombre de usuario y la contraseña inicial son su documento. */
    public static int crearUsuario(Connection con, String documento, String rol) throws SQLException {
        String hash = BCrypt.hashpw(documento, BCrypt.gensalt(10));
        return Driver.ejecutar(con, "INSERT INTO usuario (nombre_usuario, contrasena_hash, rol, activo) VALUES (?, ?, ?, 1)", documento, hash, rol);
    }

    public static boolean existeNombre(String nombreUsuario) throws SQLException {
        return Driver.consultarUno("SELECT id_usuario FROM usuario WHERE nombre_usuario = ?", rs -> rs.getInt(1), nombreUsuario) != null;
    }

    public int getIdUsuario() { return idUsuario; }
    public String getNombreUsuario() { return nombreUsuario; }
    public String getRol() { return rol; }
    public boolean isActivo() { return activo; }
}
