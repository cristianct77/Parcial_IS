package com.richpos.logica;

import com.richpos.datos.Driver;
import java.sql.SQLException;
import java.util.List;

/** Proveedor de mercancía. */
public class Proveedor {

    private int idProveedor;
    private String nit;
    private String razonSocial;

    public static List<Proveedor> consultarProveedores() throws SQLException {
        return Driver.consultar("SELECT * FROM proveedor ORDER BY razon_social", rs -> {
            Proveedor p = new Proveedor();
            p.idProveedor = rs.getInt("id_proveedor");
            p.nit = rs.getString("nit");
            p.razonSocial = rs.getString("razon_social");
            return p;
        });
    }

    public int getIdProveedor() { return idProveedor; }
    public String getNit() { return nit; }
    public String getRazonSocial() { return razonSocial; }
}
