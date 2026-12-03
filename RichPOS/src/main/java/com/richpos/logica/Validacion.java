package com.richpos.logica;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Clase de control: verifica los datos que llegan de las interfaces antes de invocar la lógica de negocio.
 * Cada método retorna true si los datos son correctos; en caso contrario deja el mensaje en {@link #getMensaje()}.
 */
public class Validacion {

    private String mensaje = "";

    /** Interfaces y roles autorizados (el Administrador accede a todas excepto la interfaz entrega). */
    private static final Map<String, Set<String>> PERMISOS = Map.ofEntries(
            Map.entry("pedidos", Set.of(Rol.ADMINISTRADOR, Rol.ATENCION)),
            Map.entry("preparacion", Set.of(Rol.ADMINISTRADOR, Rol.OPERATIVA)),
            Map.entry("domiciliarios", Set.of(Rol.ADMINISTRADOR)),
            Map.entry("despacho", Set.of(Rol.ADMINISTRADOR, Rol.OPERATIVA)),
            Map.entry("entrega", Set.of(Rol.DOMICILIARIO)),
            Map.entry("abastecimiento", Set.of(Rol.ADMINISTRADOR, Rol.OPERATIVA)),
            Map.entry("inventario", Set.of(Rol.ADMINISTRADOR, Rol.CONTABILIDAD)),
            Map.entry("precios", Set.of(Rol.ADMINISTRADOR, Rol.CONTABILIDAD)),
            Map.entry("caja", Set.of(Rol.ADMINISTRADOR, Rol.ATENCION, Rol.CONTABILIDAD)),
            Map.entry("contabilidad", Set.of(Rol.ADMINISTRADOR, Rol.CONTABILIDAD)),
            Map.entry("reportes", Set.of(Rol.ADMINISTRADOR, Rol.CONTABILIDAD)));

    public String getMensaje() {
        return mensaje;
    }

    private boolean error(String m) {
        mensaje = m;
        return false;
    }

    private boolean ok() {
        mensaje = "";
        return true;
    }

    // ------------------------------------------------------------------ acceso
    public boolean verificarAutorizacionUsuario(String rol, String interfaz) {
        Set<String> roles = PERMISOS.get(interfaz);
        if (rol == null || roles == null || !roles.contains(rol)) {
            return error("Usuario no autorizado para esta interfaz.");
        }
        return ok();
    }

    public static boolean puedeVer(String rol, String interfaz) {
        Set<String> roles = PERMISOS.get(interfaz);
        return roles != null && roles.contains(rol);
    }

    // ------------------------------------------------------------------ módulo 01
    public boolean validarDatosPedido(Integer idCliente, String metodoEntrega, String direccion, List<Pedido.DetallePedido> lineas,
                                      String estadoPago, String medioPago) {
        if (idCliente == null) {
            return error("Seleccione el cliente.");
        }
        if (!"Domicilio".equals(metodoEntrega) && !"Local".equals(metodoEntrega)) {
            return error("Seleccione el método de entrega.");
        }
        if ("Domicilio".equals(metodoEntrega) && (direccion == null || direccion.isBlank())) {
            return error("La dirección es obligatoria para entregas a domicilio.");
        }
        if (lineas == null || lineas.isEmpty()) {
            return error("Agregue al menos un producto con su peso.");
        }
        for (Pedido.DetallePedido l : lineas) {
            if (l.getPesoKg() == null || l.getPesoKg().compareTo(new BigDecimal("0.05")) < 0
                    || l.getPesoKg().compareTo(new BigDecimal("50")) > 0) {
                return error("El peso de cada producto debe estar entre 0,05 y 50 kg.");
            }
        }
        if (!"Pagado".equals(estadoPago) && !"Pendiente".equals(estadoPago)) {
            return error("Indique si el pedido queda pagado o pendiente.");
        }
        if ("Pagado".equals(estadoPago) && !"Efectivo".equals(medioPago) && !"Transferencia".equals(medioPago)) {
            return error("Indique el medio de pago.");
        }
        return ok();
    }

    public boolean validarDatosCliente(String nombre, String telefono) {
        if (nombre == null || nombre.isBlank() || nombre.length() > 80) {
            return error("El nombre del cliente es obligatorio (máximo 80 caracteres).");
        }
        if (telefono == null || !telefono.matches("\\d{10}")) {
            return error("El teléfono debe tener 10 dígitos.");
        }
        return ok();
    }

    // ------------------------------------------------------------------ módulo 02
    public boolean validarPedidoParaComanda(Integer idPedido) {
        if (idPedido == null || idPedido <= 0) {
            return error("Pedido no válido para comanda.");
        }
        return ok();
    }

    public boolean validarDatosComanda(Integer idComanda) {
        if (idComanda == null || idComanda <= 0) {
            return error("Seleccione una comanda válida.");
        }
        return ok();
    }

    public boolean validarDatosPresas(Integer idProducto, Integer cantidad) {
        if (idProducto == null || idProducto <= 0) {
            return error("Seleccione el producto.");
        }
        if (cantidad == null || cantidad <= 0) {
            return error("La cantidad de presas debe ser un entero mayor que cero.");
        }
        return ok();
    }

    public boolean validarDatosCalidad(Integer idCorte, BigDecimal temperatura) {
        if (idCorte == null || idCorte <= 0) {
            return error("Seleccione el corte.");
        }
        if (temperatura == null || temperatura.compareTo(new BigDecimal("-5")) < 0 || temperatura.compareTo(new BigDecimal("15")) > 0) {
            return error("La temperatura debe estar entre -5 y 15 °C.");
        }
        return ok();
    }

    public boolean validarDatosEmpaque(Integer idComanda, String tipoEmpaque) {
        if (idComanda == null || idComanda <= 0) {
            return error("Seleccione la comanda.");
        }
        if (!"Bandeja".equals(tipoEmpaque) && !"Bolsa".equals(tipoEmpaque)) {
            return error("Seleccione el tipo de empaque.");
        }
        return ok();
    }

    public boolean validarDatosPaquete(Integer idPaquete) {
        if (idPaquete == null || idPaquete <= 0) {
            return error("Seleccione un paquete válido.");
        }
        return ok();
    }

    public boolean validarDatosDomiciliario(String documento, String telefono, String placa) {
        return validarDatosDomiciliario(documento, null, telefono, null, placa);
    }

    public boolean validarDatosDomiciliario(String documento, String nombres, String telefono, String vehiculo, String placa) {
        if (documento == null || !documento.matches("\\d{6,10}")) {
            return error("Documento: debe ser numérico de 6 a 10 dígitos.");
        }
        if (nombres != null && nombres.isBlank()) {
            return error("Nombres: el campo es obligatorio.");
        }
        if (telefono == null || !telefono.matches("\\d{10}")) {
            return error("Teléfono: debe tener 10 dígitos.");
        }
        if (vehiculo != null && !"Moto".equals(vehiculo) && !"Bicicleta".equals(vehiculo)) {
            return error("Tipo de vehículo: seleccione Moto o Bicicleta.");
        }
        if ("Moto".equals(vehiculo) && (placa == null || !placa.toUpperCase().matches("[A-Z]{3}\\d{2}[A-Z]"))) {
            return error("Placa: obligatoria para moto con formato AAA00A.");
        }
        return ok();
    }

    public boolean validarDatosAsignacion(Integer idPaquete, Integer idDomiciliario) {
        if (idPaquete == null || idPaquete <= 0) {
            return error("Seleccione el paquete.");
        }
        if (idDomiciliario == null || idDomiciliario <= 0) {
            return error("Seleccione el domiciliario.");
        }
        return ok();
    }

    public boolean validarSesionDomiciliario(Integer idUsuario) {
        if (idUsuario == null || Domiciliario.buscarPorUsuario(idUsuario) == null) {
            return error("El usuario no corresponde a un domiciliario registrado.");
        }
        return ok();
    }

    public boolean validarDatosEntrega(Integer idEntrega) {
        if (idEntrega == null || idEntrega <= 0) {
            return error("Seleccione una entrega válida.");
        }
        return ok();
    }

    public boolean validarDatosCobro(String medioPago, BigDecimal valorRecibido, String comprobante) {
        if (!"Efectivo".equals(medioPago) && !"Transferencia".equals(medioPago)) {
            return error("Seleccione el medio de pago.");
        }
        if (valorRecibido == null || valorRecibido.signum() <= 0) {
            return error("El valor recibido debe ser mayor que cero.");
        }
        if ("Transferencia".equals(medioPago) && (comprobante == null || comprobante.trim().length() < 6 || comprobante.trim().length() > 20)) {
            return error("El comprobante de la transferencia es obligatorio (6 a 20 caracteres).");
        }
        return ok();
    }

    public boolean validarDatosNovedad(String tipo, String descripcion) {
        if (!Set.of("Cliente ausente", "Dirección incorrecta", "Rechazo del producto", "Otro").contains(tipo)) {
            return error("Seleccione el tipo de novedad.");
        }
        if (descripcion == null || descripcion.trim().length() < 10 || descripcion.trim().length() > 250) {
            return error("La descripción debe tener entre 10 y 250 caracteres.");
        }
        return ok();
    }

    // ------------------------------------------------------------------ módulo 03
    public boolean validarDatosOrden(Integer idProveedor, BigDecimal valorTotal) {
        if (idProveedor == null || idProveedor <= 0) {
            return error("Seleccione el proveedor.");
        }
        if (valorTotal == null || valorTotal.signum() <= 0) {
            return error("El valor total debe ser mayor que cero.");
        }
        return ok();
    }

    public boolean validarDatosLote(Integer idOrden, String numeroFactura, LocalDateTime fechaLlegada) {
        if (idOrden == null || idOrden <= 0) {
            return error("Seleccione la orden de compra.");
        }
        if (numeroFactura == null || numeroFactura.isBlank() || numeroFactura.length() > 20) {
            return error("El número de factura es obligatorio.");
        }
        if (fechaLlegada == null) {
            return error("La fecha y hora de llegada son obligatorias.");
        }
        return ok();
    }

    public boolean validarDatosLote(Integer idLote) {
        if (idLote == null || idLote <= 0) {
            return error("Seleccione un lote válido.");
        }
        return ok();
    }

    public boolean validarDatosFrescura(BigDecimal temperatura, String color, String olor) {
        if (temperatura == null || temperatura.compareTo(new BigDecimal("-5")) < 0 || temperatura.compareTo(new BigDecimal("15")) > 0) {
            return error("La temperatura debe estar entre -5 y 15 °C.");
        }
        if (!Set.of("Rosado uniforme", "Pálido", "Con manchas").contains(color)) {
            return error("Seleccione el color.");
        }
        if (!"Normal".equals(olor) && !"Anormal".equals(olor)) {
            return error("Seleccione el olor.");
        }
        return ok();
    }

    public boolean validarPesos(Map<Integer, BigDecimal> listaPesos) {
        if (listaPesos == null || listaPesos.isEmpty()) {
            return error("Digite el peso de al menos un producto.");
        }
        for (BigDecimal p : listaPesos.values()) {
            if (p == null || p.signum() <= 0 || p.compareTo(new BigDecimal("1000")) >= 0) {
                return error("Cada peso debe ser mayor que 0 y menor que 1000 kg.");
            }
        }
        return ok();
    }

    public boolean validarDatosFactura(String numeroFactura, List<Factura.LineaFactura> lineasFactura) {
        if (numeroFactura == null || numeroFactura.isBlank()) {
            return error("El número de factura es obligatorio.");
        }
        if (lineasFactura == null || lineasFactura.isEmpty()) {
            return error("Digite los kilos y el valor de cada producto de la factura.");
        }
        for (Factura.LineaFactura l : lineasFactura) {
            if (l.getKilosFacturados() == null || l.getKilosFacturados().signum() <= 0 || l.getValorKg() == null || l.getValorKg().signum() <= 0) {
                return error("Los kilos y el valor por kg deben ser mayores que cero.");
            }
        }
        return ok();
    }

    public boolean validarFiltro(String nombre, String estado) {
        if (nombre != null && nombre.length() > 50) {
            return error("El nombre del filtro es demasiado largo.");
        }
        if (estado != null && !estado.isEmpty() && !Set.of("Todos", "Normal", "Bajo", "Agotado").contains(estado)) {
            return error("Estado de filtro no válido.");
        }
        return ok();
    }

    public boolean validarStockMinimo(BigDecimal stockMinimoKg) {
        if (stockMinimoKg == null || stockMinimoKg.signum() <= 0 || stockMinimoKg.compareTo(new BigDecimal("500")) >= 0) {
            return error("El stock mínimo debe ser mayor que 0 y menor que 500 kg.");
        }
        return ok();
    }

    public boolean validarPermisoConsulta(Integer idUsuario, String rol) {
        if (idUsuario == null || (!Rol.CONTABILIDAD.equals(rol) && !Rol.ADMINISTRADOR.equals(rol))) {
            return error("Usuario no autorizado para consultar alertas.");
        }
        return ok();
    }

    public boolean validarDatosMerma(BigDecimal pesoKg, String motivo, String descripcion) {
        if (pesoKg == null || pesoKg.signum() <= 0) {
            return error("El peso de la merma debe ser mayor que cero.");
        }
        if (!Set.of("Deterioro", "Vencimiento", "Sustitución de pieza", "Otro").contains(motivo)) {
            return error("Seleccione el motivo de la merma.");
        }
        if ("Otro".equals(motivo) && (descripcion == null || descripcion.isBlank())) {
            return error("La descripción es obligatoria cuando el motivo es Otro.");
        }
        return ok();
    }

    // ------------------------------------------------------------------ comunes a los módulos 04 y 05
    private static final BigDecimal CIEN = new BigDecimal("100");

    private static boolean entero(BigDecimal v) {
        return v.stripTrailingZeros().scale() <= 0;
    }

    /** Periodo con fechas, la inicial no posterior a la final y de máximo {@code maxDias} días. */
    public boolean validarPeriodo(LocalDate fechaDesde, LocalDate fechaHasta, int maxDias) {
        if (fechaDesde == null || fechaHasta == null) {
            return error("Digite la fecha inicial y la fecha final del periodo.");
        }
        if (fechaDesde.isAfter(fechaHasta)) {
            return error("Revise las fechas del periodo: la fecha inicial es posterior a la final.");
        }
        if (ChronoUnit.DAYS.between(fechaDesde, fechaHasta) + 1 > maxDias) {
            return error("Revise las fechas del periodo: el máximo es de " + maxDias + " días.");
        }
        return ok();
    }

    public boolean validarPeriodo(LocalDate fechaDesde, LocalDate fechaHasta) {
        return validarPeriodo(fechaDesde, fechaHasta, 366);
    }

    public boolean validarSeleccion(Integer idRegistro) {
        if (idRegistro == null || idRegistro <= 0) {
            return error("Seleccione un registro de la lista.");
        }
        return ok();
    }

    public boolean validarPermisoConsulta(Integer idUsuario) {
        if (idUsuario == null) {
            return error("Usuario no autorizado.");
        }
        return ok();
    }

    public boolean validarDecision(String decision, String motivo) {
        if (!"Aprobar".equals(decision) && !"Rechazar".equals(decision)) {
            return error("Seleccione Aprobar o Rechazar.");
        }
        if ("Rechazar".equals(decision) && (motivo == null || motivo.trim().length() < 10)) {
            return error("Para rechazar escriba el motivo (mínimo 10 caracteres).");
        }
        if (motivo != null && motivo.length() > 200) {
            return error("El motivo admite máximo 200 caracteres.");
        }
        return ok();
    }

    // ------------------------------------------------------------------ módulo 04
    public boolean validarMargenMinimo(BigDecimal margenMinimoPct) {
        if (margenMinimoPct == null || margenMinimoPct.signum() < 0 || margenMinimoPct.compareTo(new BigDecimal("200")) > 0
                || margenMinimoPct.stripTrailingZeros().scale() > 1) {
            return error("El margen mínimo debe ser un número entre 0 y 200 con máximo un decimal.");
        }
        return ok();
    }

    public boolean validarDatosPrecio(BigDecimal precioKg, LocalDate fechaInicio) {
        if (precioKg == null || precioKg.signum() <= 0 || !entero(precioKg) || precioKg.remainder(CIEN).signum() != 0) {
            return error("Precio por kilo: digite un valor mayor que 0, sin decimales y múltiplo de $100.");
        }
        if (fechaInicio == null || fechaInicio.isBefore(LocalDate.now())) {
            return error("Fecha de inicio: debe ser igual o posterior a hoy.");
        }
        return ok();
    }

    public boolean validarFiltroHistorial(Integer idProducto, LocalDate fechaDesde, LocalDate fechaHasta) {
        if (idProducto == null) {
            return error("Seleccione el producto.");
        }
        return validarPeriodo(fechaDesde, fechaHasta, 366);
    }

    public boolean validarDatosPromocion(String tipo, BigDecimal valor, BigDecimal pesoMinimoKg, LocalDate fechaInicio, LocalDate fechaFin) {
        if (!"Porcentaje".equals(tipo) && !"Precio especial".equals(tipo)) {
            return error("Tipo de descuento: seleccione Porcentaje o Precio especial.");
        }
        if (valor == null || valor.signum() <= 0) {
            return error("Valor: digite un valor mayor que 0.");
        }
        if ("Porcentaje".equals(tipo) && (valor.compareTo(BigDecimal.ONE) < 0 || valor.compareTo(new BigDecimal("50")) > 0)) {
            return error("Valor: el porcentaje debe estar entre 1 y 50.");
        }
        if (pesoMinimoKg == null || pesoMinimoKg.compareTo(new BigDecimal("0.50")) < 0 || pesoMinimoKg.compareTo(new BigDecimal("20")) > 0) {
            return error("Peso mínimo: debe estar entre 0,50 y 20,00 kg.");
        }
        if (fechaInicio == null || fechaFin == null || fechaInicio.isBefore(LocalDate.now())) {
            return error("Vigencia: la fecha de inicio debe ser igual o posterior a hoy.");
        }
        if (fechaFin.isBefore(fechaInicio) || ChronoUnit.DAYS.between(fechaInicio, fechaFin) + 1 > 31) {
            return error("Vigencia: la fecha de fin debe ser posterior al inicio y la vigencia máxima es de 31 días.");
        }
        return ok();
    }

    public boolean validarDatosLista(String observacion) {
        if (observacion != null && observacion.length() > 200) {
            return error("La observación admite máximo 200 caracteres.");
        }
        return ok();
    }

    // ------------------------------------------------------------------ módulo 05
    public boolean validarBaseInicial(BigDecimal baseInicial) {
        if (baseInicial == null || baseInicial.signum() < 0 || baseInicial.compareTo(new BigDecimal("1000000")) > 0 || !entero(baseInicial)) {
            return error("La base inicial debe estar entre $0 y $1.000.000, sin decimales.");
        }
        return ok();
    }

    public boolean validarDatosGasto(String descripcion, BigDecimal valor, LocalDate fechaGasto, String medioPago, String numeroSoporte) {
        if (descripcion == null || descripcion.trim().length() < 5 || descripcion.length() > 120) {
            return error("Descripción: escriba entre 5 y 120 caracteres.");
        }
        if (valor == null || valor.signum() <= 0 || !entero(valor)) {
            return error("Valor: digite un valor mayor que 0 sin decimales.");
        }
        if (fechaGasto == null || fechaGasto.isAfter(LocalDate.now())) {
            return error("Fecha: la fecha del gasto no puede ser posterior a hoy.");
        }
        if (!"Efectivo".equals(medioPago) && !"Transferencia".equals(medioPago)) {
            return error("Seleccione el medio de pago.");
        }
        if (numeroSoporte == null || numeroSoporte.isBlank() || numeroSoporte.length() > 20) {
            return error("Soporte: digite el número de la factura o recibo (máximo 20 caracteres).");
        }
        return ok();
    }

    public boolean validarArqueo(BigDecimal efectivoContado, String observacion) {
        if (efectivoContado == null || efectivoContado.signum() < 0 || !entero(efectivoContado)) {
            return error("Efectivo contado: digite un valor mayor o igual a 0 sin decimales.");
        }
        if (observacion != null && observacion.length() > 200) {
            return error("La observación admite máximo 200 caracteres.");
        }
        return ok();
    }

    public boolean validarFiltroProveedor(Integer idProveedor) {
        if (idProveedor != null && idProveedor <= 0) {
            return error("Seleccione un proveedor válido.");
        }
        return ok();
    }

    public boolean validarDatosPago(BigDecimal valor, String medioPago, String comprobante) {
        if (valor == null || valor.signum() <= 0 || !entero(valor)) {
            return error("Valor: digite un valor mayor que 0 sin decimales.");
        }
        if (!"Efectivo".equals(medioPago) && !"Transferencia".equals(medioPago)) {
            return error("Seleccione el medio de pago.");
        }
        if ("Transferencia".equals(medioPago) && (comprobante == null || comprobante.isBlank() || comprobante.length() > 20)) {
            return error("Para transferencias digite el número del comprobante (máximo 20 caracteres).");
        }
        return ok();
    }

    public boolean validarParametrosReporte(LocalDate fechaDesde, LocalDate fechaHasta, String canal) {
        if (!Set.of("Todos", "Local", "Domicilio").contains(canal == null ? "" : canal)) {
            return error("Seleccione el canal: Todos, Local o Domicilio.");
        }
        return validarPeriodo(fechaDesde, fechaHasta, 366);
    }

    public boolean validarFormato(Integer idReporte, String formato) {
        if (idReporte == null) {
            return error("Seleccione el reporte.");
        }
        if (!"CSV".equals(formato)) {
            return error("Formato no soportado.");
        }
        return ok();
    }
}
