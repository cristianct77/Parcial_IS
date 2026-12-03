package com.richpos.logica;

import com.richpos.datos.Driver;
import java.sql.SQLException;
import java.util.List;

/** Categoría de los gastos operativos (módulo 05). */
public class CategoriaGasto {

    private int idCategoria;
    private String nombre;

    public static List<CategoriaGasto> consultarCategoriasActivas() throws SQLException {
        return Driver.consultar("SELECT * FROM categoria_gasto WHERE activa = 1 ORDER BY nombre", rs -> {
            CategoriaGasto c = new CategoriaGasto();
            c.idCategoria = rs.getInt("id_categoria");
            c.nombre = rs.getString("nombre");
            return c;
        });
    }

    public int getIdCategoria() { return idCategoria; }
    public String getNombre() { return nombre; }
}
