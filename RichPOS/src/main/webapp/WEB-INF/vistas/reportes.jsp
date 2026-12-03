<%@ include file="_encabezado.jspf" %>
<h2>Interfaz reportes</h2>

<div class="panel">
    <h3>Generar reporte de ventas</h3>
    <form method="post" action="${pageContext.request.contextPath}/reportes" class="grid">
        <input type="hidden" name="accion" value="generarReporte">
        <div><label>Desde</label><input type="date" name="fechaDesde" value="${inicioMes}" required></div>
        <div><label>Hasta</label><input type="date" name="fechaHasta" value="${hoy}" required></div>
        <div><label>Canal</label><select name="canal"><option>Todos</option><option>Local</option><option>Domicilio</option></select></div>
        <div><button type="submit">Generar reporte</button></div>
    </form>
</div>

<c:if test="${not empty reporte}">
<div class="panel">
    <h3>${reporte.codigo} · ${reporte.periodo} · canal ${reporte.canal}</h3>
    <table>
        <tr><th>Pedidos</th><th>Total bruto</th><th>Descuentos por promoción</th><th>Total neto</th></tr>
        <tr><td>${reporte.numPedidos}</td><td>$<fmt:formatNumber value="${reporte.totalBruto}" maxFractionDigits="0"/></td>
            <td>$<fmt:formatNumber value="${reporte.totalDescuentos}" maxFractionDigits="0"/></td><td><b>$<fmt:formatNumber value="${reporte.totalNeto}" maxFractionDigits="0"/></b></td></tr>
    </table>
    <div class="grid" style="margin-top:10px;align-items:start">
        <div><table><tr><th>Día</th><th>Pedidos</th><th>Neto</th></tr>
            <c:forEach var="f" items="${reporte.porDia}"><tr><td>${f.etiqueta}</td><td>${f.cantidad}</td><td>$<fmt:formatNumber value="${f.valor}" maxFractionDigits="0"/></td></tr></c:forEach></table></div>
        <div><table><tr><th>Medio de pago</th><th>Pedidos</th><th>Neto</th></tr>
            <c:forEach var="f" items="${reporte.porMedio}"><tr><td>${f.etiqueta}</td><td>${f.cantidad}</td><td>$<fmt:formatNumber value="${f.valor}" maxFractionDigits="0"/></td></tr></c:forEach></table></div>
        <div><table><tr><th>Producto</th><th>Kg</th><th>Neto</th></tr>
            <c:forEach var="f" items="${reporte.porProducto}"><tr><td><c:out value="${f.etiqueta}"/></td><td>${f.cantidad}</td><td>$<fmt:formatNumber value="${f.valor}" maxFractionDigits="0"/></td></tr></c:forEach></table></div>
    </div>
</div>
</c:if>

<div class="panel">
    <h3>Exportar reporte a Excel o CSV · reportes generados</h3>
    <table>
        <tr><th>Reporte</th><th>Periodo</th><th>Canal</th><th>Pedidos</th><th>Total neto</th><th>Acción</th></tr>
        <c:forEach var="r" items="${reportes}">
            <tr><td><a href="${pageContext.request.contextPath}/reportes?ver=${r.idReporte}">${r.codigo}</a></td><td>${r.periodo}</td><td>${r.canal}</td><td>${r.numPedidos}</td>
                <td>$<fmt:formatNumber value="${r.totalNeto}" maxFractionDigits="0"/></td>
                <td><form method="get" action="${pageContext.request.contextPath}/reportes">
                    <input type="hidden" name="exportar" value="1"><input type="hidden" name="idReporte" value="${r.idReporte}">
                    <select name="formato"><option value="CSV">CSV (Excel)</option></select>
                    <button type="submit">Exportar</button></form></td></tr>
        </c:forEach>
        <c:if test="${empty reportes}"><tr><td colspan="6" class="muted">No hay reportes generados.</td></tr></c:if>
    </table>
</div>

<div class="panel">
    <h3>Calcular utilidad del periodo</h3>
    <form method="post" action="${pageContext.request.contextPath}/reportes" class="grid">
        <input type="hidden" name="accion" value="calcularUtilidad">
        <div><label>Desde</label><input type="date" name="fechaDesde" value="${inicioMes}" required></div>
        <div><label>Hasta</label><input type="date" name="fechaHasta" value="${hoy}" required></div>
        <div><button type="submit">Calcular utilidad</button></div>
    </form>
    <table style="margin-top:10px">
        <tr><th>Periodo</th><th>Ventas netas</th><th>Costo de ventas</th><th>Mermas</th><th>Gastos</th><th>Utilidad bruta</th><th>Utilidad neta</th><th>Margen neto</th><th>Estado</th></tr>
        <c:forEach var="e" items="${estados}">
            <tr><td>${e.periodo}</td><td>$<fmt:formatNumber value="${e.ventasNetas}" maxFractionDigits="0"/></td><td>$<fmt:formatNumber value="${e.costoVentas}" maxFractionDigits="0"/></td>
                <td>$<fmt:formatNumber value="${e.mermas}" maxFractionDigits="0"/></td><td>$<fmt:formatNumber value="${e.gastos}" maxFractionDigits="0"/></td>
                <td>$<fmt:formatNumber value="${e.utilidadBruta}" maxFractionDigits="0"/></td><td><b>$<fmt:formatNumber value="${e.utilidadNeta}" maxFractionDigits="0"/></b></td>
                <td>${e.margenNetoPct} %</td><td>${e.estado}</td></tr>
        </c:forEach>
        <c:if test="${empty estados}"><tr><td colspan="9" class="muted">No hay estados de resultados calculados.</td></tr></c:if>
    </table>
</div>
<%@ include file="_pie.jspf" %>
