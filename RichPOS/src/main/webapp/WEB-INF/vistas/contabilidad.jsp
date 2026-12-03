<%@ include file="_encabezado.jspf" %>
<h2>Interfaz contabilidad</h2>
<c:set var="esAdmin" value="${sessionScope.usuario.rol eq 'Administrador'}"/>

<div class="panel">
    <h3>Registrar gasto operativo</h3>
    <form method="post" action="${pageContext.request.contextPath}/contabilidad" class="grid">
        <input type="hidden" name="accion" value="registrarGasto">
        <div><label>Categoría</label><select name="idCategoria"><c:forEach var="c" items="${categorias}"><option value="${c.idCategoria}"><c:out value="${c.nombre}"/></option></c:forEach></select></div>
        <div><label>Descripción</label><input name="descripcion" maxlength="120" required></div>
        <div><label>Valor</label><input name="valor" required></div>
        <div><label>Fecha del gasto</label><input type="date" name="fechaGasto" value="${hoy}" max="${hoy}" required></div>
        <div><label>Medio de pago</label><select name="medioPago"><option>Efectivo</option><option>Transferencia</option></select></div>
        <div><label>Número de soporte</label><input name="numeroSoporte" maxlength="20" required></div>
        <div><button type="submit">Registrar gasto</button></div>
    </form>
    <p class="muted">Los gastos mayores a $500.000 quedan Pendientes de aprobación del administrador. Un gasto en efectivo sale de la caja abierta de esa fecha.</p>
</div>

<div class="panel">
    <h3>Aprobar gasto · gastos pendientes</h3>
    <table>
        <tr><th>Gasto</th><th>Categoría</th><th>Descripción</th><th>Valor</th><th>Fecha</th><th>Soporte</th><th>Decisión</th></tr>
        <c:forEach var="g" items="${pendientes}">
            <tr><td>${g.codigo}</td><td>${g.categoria}</td><td><c:out value="${g.descripcion}"/></td><td>$<fmt:formatNumber value="${g.valor}" maxFractionDigits="0"/></td>
                <td>${g.fechaGastoTexto}</td><td><c:out value="${g.numeroSoporte}"/></td>
                <td><c:choose><c:when test="${esAdmin}">
                    <form method="post" action="${pageContext.request.contextPath}/contabilidad">
                        <input type="hidden" name="accion" value="decidirGasto"><input type="hidden" name="idGasto" value="${g.idGasto}">
                        <select name="decision"><option>Aprobar</option><option>Rechazar</option></select>
                        <input name="motivo" placeholder="Motivo (para rechazar)" maxlength="200">
                        <button type="submit">Registrar decisión</button></form></c:when>
                    <c:otherwise><span class="muted">Lo aprueba el administrador</span></c:otherwise></c:choose></td></tr>
        </c:forEach>
        <c:if test="${empty pendientes}"><tr><td colspan="7" class="muted">No hay gastos pendientes.</td></tr></c:if>
    </table>
</div>

<div class="panel">
    <h3>Consultar gastos del periodo</h3>
    <form method="get" action="${pageContext.request.contextPath}/contabilidad" class="grid">
        <div><label>Desde</label><input type="date" name="gDesde" value="${gDesde}"></div>
        <div><label>Hasta</label><input type="date" name="gHasta" value="${gHasta}"></div>
        <div><label>Categoría</label><select name="gCategoria"><option value="">Todas</option>
            <c:forEach var="c" items="${categorias}"><option value="${c.idCategoria}" ${param.gCategoria eq c.idCategoria ? 'selected' : ''}><c:out value="${c.nombre}"/></option></c:forEach></select></div>
        <div><button type="submit">Consultar</button></div>
    </form>
    <table style="margin-top:10px">
        <tr><th>Gasto</th><th>Fecha</th><th>Categoría</th><th>Descripción</th><th>Medio</th><th>Valor</th><th>Estado</th></tr>
        <c:forEach var="g" items="${gastos}">
            <tr><td>${g.codigo}</td><td>${g.fechaGastoTexto}</td><td>${g.categoria}</td><td><c:out value="${g.descripcion}"/></td><td>${g.medioPago}</td>
                <td>$<fmt:formatNumber value="${g.valor}" maxFractionDigits="0"/></td>
                <td><span class="tag ${g.estado eq 'Rechazado' ? 'tr' : (g.estado eq 'Pendiente' ? 'ty' : 'tg')}">${g.estado}</span></td></tr>
        </c:forEach>
        <c:if test="${empty gastos}"><tr><td colspan="7" class="muted">No hay gastos en el periodo.</td></tr></c:if>
    </table>
    <c:if test="${not empty totales}">
    <table style="margin-top:10px">
        <tr><th>Categoría (gastos Registrados y Aprobados)</th><th>Total</th></tr>
        <c:set var="sumaGastos" value="${0}"/>
        <c:forEach var="t" items="${totales}">
            <tr><td>${t.key}</td><td>$<fmt:formatNumber value="${t.value}" maxFractionDigits="0"/></td></tr>
            <c:set var="sumaGastos" value="${sumaGastos + t.value}"/>
        </c:forEach>
        <tr><td><b>Total del periodo</b></td><td><b>$<fmt:formatNumber value="${sumaGastos}" maxFractionDigits="0"/></b></td></tr>
    </table>
    </c:if>
</div>

<div class="panel">
    <h3>Consultar cuentas por pagar</h3>
    <form method="get" action="${pageContext.request.contextPath}/contabilidad" class="grid">
        <div><label>Proveedor</label><select name="proveedor"><option value="">Todos</option>
            <c:forEach var="p" items="${proveedores}"><option value="${p.idProveedor}" ${param.proveedor eq p.idProveedor ? 'selected' : ''}><c:out value="${p.razonSocial}"/></option></c:forEach></select></div>
        <div><button type="submit">Consultar</button></div>
    </form>
    <table style="margin-top:10px">
        <tr><th>Factura</th><th>Proveedor</th><th>Valor</th><th>Pagado</th><th>Saldo</th><th>Vence</th><th>Días</th><th>Estado de pago</th></tr>
        <c:forEach var="f" items="${cuentas}">
            <tr><td><c:out value="${f.numero}"/></td><td><c:out value="${f.proveedor}"/></td><td>$<fmt:formatNumber value="${f.valorTotal}" maxFractionDigits="0"/></td>
                <td>$<fmt:formatNumber value="${f.valorPagado}" maxFractionDigits="0"/></td><td><b>$<fmt:formatNumber value="${f.saldo}" maxFractionDigits="0"/></b></td>
                <td>${f.fechaVencimiento}</td><td><span class="tag ${f.diasParaVencer lt 0 ? 'tr' : 'tg'}">${f.diasParaVencer}</span></td><td>${f.estadoPago}</td></tr>
        </c:forEach>
        <c:if test="${empty cuentas}"><tr><td colspan="8" class="muted">No hay cuentas por pagar.</td></tr></c:if>
        <c:if test="${not empty cuentas}"><tr><td colspan="4"><b>Total por pagar</b></td><td colspan="4"><b>$<fmt:formatNumber value="${totalPorPagar}" maxFractionDigits="0"/></b></td></tr></c:if>
    </table>
</div>

<div class="panel">
    <h3>Registrar pago a proveedor</h3>
    <form method="post" action="${pageContext.request.contextPath}/contabilidad" class="grid">
        <input type="hidden" name="accion" value="registrarPago">
        <div><label>Factura</label><select name="idFactura"><c:forEach var="f" items="${cuentas}"><option value="${f.idFactura}"><c:out value="${f.numero}"/> · <c:out value="${f.proveedor}"/> · saldo $<fmt:formatNumber value="${f.saldo}" maxFractionDigits="0"/></option></c:forEach></select></div>
        <div><label>Valor</label><input name="valor" required></div>
        <div><label>Medio de pago</label><select name="medioPago"><option>Transferencia</option><option>Efectivo</option></select></div>
        <div><label>Comprobante (transferencia)</label><input name="comprobante" maxlength="20"></div>
        <div><button type="submit">Registrar pago</button></div>
    </form>
</div>
<%@ include file="_pie.jspf" %>
