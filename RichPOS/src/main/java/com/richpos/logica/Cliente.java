package com.richpos.logica;

import com.richpos.datos.Driver;
import java.sql.SQLException;
import java.util.List;

/** Cliente que solicita pedidos (módulo 01). */
public class Cliente {

    private int idCliente;
    private String nombre;
    private String tipoPersona;
    private String telefono;
    private String direccion;

    public static List<Cliente> consultarClientes() throws SQLException {
        return Driver.consultar("SELECT * FROM cliente ORDER BY nombre", rs -> {
            Cliente c = new Cliente();
            c.idCliente = rs.getInt("id_cliente");
            c.nombre = rs.getString("nombre");
            c.tipoPersona = rs.getString("tipo_persona");
            c.telefono = rs.getString("telefono");
            c.direccion = rs.getString("direccion");
            return c;
        });
    }

    public static int registrarCliente(String nombre, String tipoPersona, String telefono, String direccion) throws SQLException {
        return Driver.ejecutar("INSERT INTO cliente (nombre, tipo_persona, telefono, direccion) VALUES (?, ?, ?, ?)",
                nombre.trim(), "Jurídica".equals(tipoPersona) ? "Jurídica" : "Natural", telefono, direccion == null || direccion.isBlank() ? null : direccion.trim());
    }

    public int getIdCliente() { return idCliente; }
    public String getNombre() { return nombre; }
    public String getTipoPersona() { return tipoPersona; }
    public String getTelefono() { return telefono; }
    public String getDireccion() { return direccion; }
}
