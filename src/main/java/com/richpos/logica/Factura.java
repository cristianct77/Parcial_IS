package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Factura del proveedor que respalda un lote. */
public class Factura {

    public static final BigDecimal TOLERANCIA = new BigDecimal("0.02");

    /** Línea digitada de la factura. */
    public static class LineaFactura {
        private final int idProducto;
        private final BigDecimal kilosFacturados;
        private final BigDecimal valorKg;

        public LineaFactura(int idProducto, BigDecimal kilosFacturados, BigDecimal valorKg) {
            this.idProducto = idProducto;
            this.kilosFacturados = kilosFacturados;
            this.valorKg = valorKg;
        }

        public int getIdProducto() { return idProducto; }
        public BigDecimal getKilosFacturados() { return kilosFacturados; }
        public BigDecimal getValorKg() { return valorKg; }
    }

    /** Resultado del contraste de una línea. */
    public static class Diferencia {
        private String producto;
        private BigDecimal kilosFacturados;
        private BigDecimal kilosPesados;
        private BigDecimal porcentaje;
        private BigDecimal valor;
        private boolean dentroTolerancia;

        public String getProducto() { return producto; }
        public BigDecimal getKilosFacturados() { return kilosFacturados; }
        public BigDecimal getKilosPesados() { return kilosPesados; }
        public BigDecimal getPorcentaje() { return porcentaje; }
        public BigDecimal getValor() { return valor; }
        public boolean isDentroTolerancia() { return dentroTolerancia; }
    }

    private String estado;
    private List<Diferencia> diferencias = new ArrayList<>();

    /** Regla: el lote debe estar Pesado y sin factura registrada. */
    public static boolean verificarLotePesado(int idLote) throws SQLException {
        return Lote.verificarEstadoLote(idLote, "Pesado")
                && Driver.consultarUno("SELECT id_factura FROM factura WHERE id_lote = ?", rs -> rs.getInt(1), idLote) == null;
    }

    /**
     * Compara cada línea de la factura con el peso registrado; la factura queda Conciliada si todas las diferencias
     * son de máximo 2 %, o Con diferencias en caso contrario.
     */
    public static Factura contrastarFactura(int idLote, String numeroFactura, List<LineaFactura> lineasFactura) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            Lote lote = Lote.buscar(con, idLote);
            Map<Integer, Lote.DetalleLote> pesados = new HashMap<>();
            for (Lote.DetalleLote dl : Lote.consultarDetalle(con, idLote)) {
                pesados.put(dl.getIdProducto(), dl);
            }
            Factura f = new Factura();
            boolean conciliada = true;
            BigDecimal total = BigDecimal.ZERO;
            for (LineaFactura l : lineasFactura) {
                Lote.DetalleLote dl = pesados.get(l.idProducto);
                BigDecimal pesado = dl == null ? BigDecimal.ZERO : dl.getPesoKg();
                Diferencia d = new Diferencia();
                d.producto = dl == null ? ("Producto " + l.idProducto) : dl.getNombreProducto();
                d.kilosFacturados = l.kilosFacturados;
                d.kilosPesados = pesado;
                BigDecimal dif = l.kilosFacturados.subtract(pesado);
                d.porcentaje = pesado.signum() == 0 ? BigDecimal.ONE : dif.abs().divide(pesado, 4, RoundingMode.HALF_UP);
                d.valor = dif.abs().multiply(l.valorKg).setScale(0, RoundingMode.HALF_UP);
                d.dentroTolerancia = d.porcentaje.compareTo(TOLERANCIA) <= 0;
                conciliada &= d.dentroTolerancia;
                total = total.add(l.kilosFacturados.multiply(l.valorKg));
                f.diferencias.add(d);
            }
            f.estado = conciliada ? "Conciliada" : "Con diferencias";
            int idFactura = Driver.ejecutar(con, "INSERT INTO factura (numero, id_lote, id_proveedor, valor_total, estado, fecha_registro) VALUES (?, ?, ?, ?, ?, NOW())",
                    numeroFactura.trim(), idLote, lote.getIdProveedor(), total.setScale(2, RoundingMode.HALF_UP), f.estado);
            for (LineaFactura l : lineasFactura) {
                Lote.DetalleLote dl = pesados.get(l.idProducto);
                BigDecimal pesado = dl == null ? BigDecimal.ZERO : dl.getPesoKg();
                Driver.ejecutar(con, "INSERT INTO detalle_factura (id_factura, id_producto, kilos_facturados, valor_kg, diferencia_kg) VALUES (?, ?, ?, ?, ?)",
                        idFactura, l.idProducto, l.kilosFacturados, l.valorKg, l.kilosFacturados.subtract(pesado));
            }
            con.commit();
            return f;
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    public String getEstado() { return estado; }
    public List<Diferencia> getDiferencias() { return diferencias; }
}
