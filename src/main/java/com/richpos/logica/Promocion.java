package com.richpos.logica;

import com.richpos.datos.Driver;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Promoción por producto (módulo 04). Estados: Pendiente, Aprobada, Rechazada, Activa, Finalizada, Cancelada. */
public class Promocion {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private int idPromocion;
    private String codigo;
    private String nombre;
    private int idProducto;
    private String nombreProducto;
    private String tipo;
    private BigDecimal valor;
    private BigDecimal pesoMinimoKg;
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private String estado;
    private String motivoRechazo;
    private BigDecimal precioVigente;
    private BigDecimal margenMinimo;
    private BigDecimal costoRef;

    static Promocion mapear(ResultSet rs) throws SQLException {
        Promocion p = new Promocion();
        p.idPromocion = rs.getInt("id_promocion");
        p.codigo = rs.getString("codigo");
        p.nombre = rs.getString("nombre");
        p.idProducto = rs.getInt("id_producto");
        p.nombreProducto = rs.getString("nombre_producto");
        p.tipo = rs.getString("tipo");
        p.valor = rs.getBigDecimal("valor");
        p.pesoMinimoKg = rs.getBigDecimal("peso_minimo_kg");
        p.fechaInicio = rs.getDate("fecha_inicio").toLocalDate();
        p.fechaFin = rs.getDate("fecha_fin").toLocalDate();
        p.estado = rs.getString("estado");
        p.motivoRechazo = rs.getString("motivo_rechazo");
        p.precioVigente = rs.getBigDecimal("precio_kg");
        p.margenMinimo = rs.getBigDecimal("margen_minimo_pct");
        return p;
    }

    private static final String SELECT = "SELECT pm.*, pr.nombre AS nombre_producto, pr.precio_kg, pr.margen_minimo_pct FROM promocion pm "
            + "JOIN producto pr ON pr.id_producto = pm.id_producto ";

    /** Aprobada → Activa cuando llega la fecha de inicio; Aprobada o Activa → Finalizada cuando vence la fecha de fin. */
    public static int actualizarEstadosVigencia() throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            int n = Driver.ejecutar(con, "UPDATE promocion SET estado = 'Finalizada' WHERE estado IN ('Aprobada', 'Activa') AND fecha_fin < CURDATE()");
            return n + Driver.ejecutar(con, "UPDATE promocion SET estado = 'Activa' WHERE estado = 'Aprobada' AND fecha_inicio <= CURDATE() AND fecha_fin >= CURDATE()");
        }
    }

    /** Regla de HU-60: el producto no tiene otra promoción Pendiente, Aprobada o Activa en fechas que se crucen. Retorna el mensaje o null. */
    public static String verificarCruceVigencia(int idProducto, LocalDate fechaInicio, LocalDate fechaFin) throws SQLException {
        String c = Driver.consultarUno("SELECT codigo FROM promocion WHERE id_producto = ? AND estado IN ('Pendiente', 'Aprobada', 'Activa') "
                + "AND fecha_inicio <= ? AND fecha_fin >= ? LIMIT 1", rs -> rs.getString(1), idProducto, fechaFin, fechaInicio);
        return c == null ? null : "El producto ya tiene la promoción " + c + " en esas fechas.";
    }

    public static Resultado crearPromocion(String nombre, int idProducto, String tipo, BigDecimal valor, BigDecimal pesoMinimoKg,
                                           LocalDate fechaInicio, LocalDate fechaFin, int idUsuario) throws SQLException {
        Connection con = Driver.solicitarConexion();
        try {
            con.setAutoCommit(false);
            Producto p = Producto.buscar(con, idProducto);
            if (p == null || !p.isActivo()) {
                Driver.revertir(con);
                return Resultado.error("El producto no está activo.");
            }
            if ("Precio especial".equals(tipo) && valor.compareTo(p.getPrecioKg()) >= 0) {
                Driver.revertir(con);
                return Resultado.error("Valor: el precio especial debe ser menor que el precio vigente de " + Formato.pesos(p.getPrecioKg()) + ".");
            }
            String nom = nombre == null || nombre.isBlank() ? "Promoción " + p.getNombre() : nombre.trim();
            int siguiente = Driver.consultarUno(con, "SELECT COALESCE(MAX(id_promocion), 0) + 1 FROM promocion FOR UPDATE", rs -> rs.getInt(1));
            String cod = String.format("PROMO-%03d", siguiente);
            Driver.ejecutar(con, "INSERT INTO promocion (codigo, nombre, id_producto, tipo, valor, peso_minimo_kg, fecha_inicio, fecha_fin, id_usuario_crea, fecha_creacion, estado) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), 'Pendiente')", cod, nom.length() > 60 ? nom.substring(0, 60) : nom, idProducto, tipo, valor,
                    pesoMinimoKg, fechaInicio, fechaFin, idUsuario);
            con.commit();
            return Resultado.ok("Promoción " + cod + " creada en estado Pendiente; Contabilidad y Finanzas debe aprobarla.");
        } catch (SQLException e) {
            Driver.revertir(con);
            throw e;
        } finally {
            Driver.cerrarConexion(con);
        }
    }

    /** Promociones Pendientes con el costo de referencia para calcular el margen con descuento. */
    public static List<Promocion> consultarPromocionesPendientes() throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            List<Promocion> l = Driver.consultar(con, SELECT + "WHERE pm.estado = 'Pendiente' ORDER BY pm.fecha_inicio", Promocion::mapear);
            for (Promocion p : l) {
                p.costoRef = MovimientoInventario.consultarUltimoCosto(con, p.idProducto);
            }
            return l;
        }
    }

    public static List<Promocion> consultarRecientes() throws SQLException {
        actualizarEstadosVigencia();
        return Driver.consultar(SELECT + "ORDER BY pm.id_promocion DESC LIMIT 15", Promocion::mapear);
    }

    /** Regla de HU-73: solo se aprueba si el margen con descuento es mayor o igual al mínimo. Retorna el mensaje o null. */
    public static String verificarMargenPromocion(int idPromocion, String decision) throws SQLException {
        try (Connection con = Driver.solicitarConexion()) {
            Promocion p = Driver.consultarUno(con, SELECT + "WHERE pm.id_promocion = ?", Promocion::mapear, idPromocion);
            if (p == null || !"Pendiente".equals(p.estado)) {
                return "La promoción ya no está pendiente.";
            }
            if ("Aprobar".equals(decision)) {
                p.costoRef = MovimientoInventario.consultarUltimoCosto(con, p.idProducto);
                BigDecimal m = p.getMargenConDescuento();
                if (m != null && m.compareTo(p.margenMinimo) < 0) {
                    return "El margen con descuento es " + Formato.pct(m) + ", menor al mínimo de " + Formato.pct(p.margenMinimo) + ".";
                }
            }
            return null;
        }
    }

    public static Resultado decidirPromocion(int idPromocion, String decision, String motivo, int idUsuario) throws SQLException {
        String estado = "Aprobar".equals(decision) ? "Aprobada" : "Rechazada";
        int n = Driver.ejecutar("UPDATE promocion SET estado = ?, motivo_rechazo = ?, id_usuario_decide = ? WHERE id_promocion = ? AND estado = 'Pendiente'",
                estado, "Rechazada".equals(estado) ? motivo.trim() : null, idUsuario, idPromocion);
        if (n == 0) {
            return Resultado.error("La promoción ya no está pendiente.");
        }
        actualizarEstadosVigencia();
        String cod = Driver.consultarUno("SELECT CONCAT(codigo, ' quedó ', estado) FROM promocion WHERE id_promocion = ?", rs -> rs.getString(1), idPromocion);
        return Resultado.ok("La promoción " + cod + ".");
    }

    /** Promoción Activa del producto en la fecha actual, o null. */
    public static Promocion consultarPromocionActiva(Connection con, int idProducto) throws SQLException {
        return Driver.consultarUno(con, SELECT + "WHERE pm.id_producto = ? AND pm.estado = 'Activa' AND CURDATE() BETWEEN pm.fecha_inicio AND pm.fecha_fin "
                + "ORDER BY pm.id_promocion DESC LIMIT 1", Promocion::mapear, idProducto);
    }

    /** Precio por kilo con el descuento de la promoción, sin decimales. */
    public BigDecimal calcularPrecioConDescuento(BigDecimal precioKg) {
        if ("Precio especial".equals(tipo)) {
            return valor.setScale(0, RoundingMode.HALF_UP);
        }
        return precioKg.multiply(new BigDecimal("100").subtract(valor)).divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP);
    }

    public BigDecimal getPrecioConDescuento() { return precioVigente == null ? null : calcularPrecioConDescuento(precioVigente); }
    public BigDecimal getMargenConDescuento() { return precioVigente == null ? null : PrecioProducto.calcularMargen(getPrecioConDescuento(), costoRef); }

    /** Texto de la condición, por ejemplo “8 % desde 2,00 kg”. */
    public String getCondicion() {
        String v = "Porcentaje".equals(tipo) ? valor.stripTrailingZeros().toPlainString().replace('.', ',') + " %" : Formato.pesos(valor) + "/kg";
        return v + " desde " + pesoMinimoKg.toPlainString().replace('.', ',') + " kg";
    }

    public int getIdPromocion() { return idPromocion; }
    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public int getIdProducto() { return idProducto; }
    public String getNombreProducto() { return nombreProducto; }
    public String getTipo() { return tipo; }
    public BigDecimal getValor() { return valor; }
    public BigDecimal getPesoMinimoKg() { return pesoMinimoKg; }
    public LocalDate getFechaInicio() { return fechaInicio; }
    public LocalDate getFechaFin() { return fechaFin; }
    public String getVigencia() { return fechaInicio.format(DMY) + " a " + fechaFin.format(DMY); }
    public String getEstado() { return estado; }
    public String getMotivoRechazo() { return motivoRechazo; }
    public BigDecimal getPrecioVigente() { return precioVigente; }
    public BigDecimal getMargenMinimo() { return margenMinimo; }
    public BigDecimal getCostoRef() { return costoRef; }
}
