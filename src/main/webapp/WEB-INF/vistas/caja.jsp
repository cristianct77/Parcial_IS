<%@ include file="_encabezado.jspf" %>
<h2>Interfaz caja</h2>
<c:set var="rol" value="${sessionScope.usuario.rol}"/>

<c:choose>
<c:when test="${empty caja}">
<div class="panel">
    <h3>Abrir caja</h3>
    <c:choose><c:when test="${rol eq 'Atención al Cliente' or rol eq 'Administrador'}">
    <form method="post" action="${pageContext.request.contextPath}/caja" class="grid">
        <input type="hidden" name="accion" value="abrirCaja">
        <div><label>Fecha</label><b>${hoy}</b></div>
        <div><label>Base inicial en efectivo</label><input name="baseInicial" required></div>
        <div><button type="submit">Abrir caja</button></div>
    </form>
    </c:when><c:otherwise><p class="muted">La caja de hoy no se ha abierto. La abre Atención al Cliente.</p></c:otherwise></c:choose>
</div>
</c:when>
<c:otherwise>
<div class="panel">
    <h3>Caja del ${caja.fechaTexto} · <span class="tag ${caja.estado eq 'Abierta' ? 'tb' : (caja.estado eq 'Cerrada' ? 'tg' : 'tr')}">${caja.estado}</span></h3>
    <p>Abierta por ${caja.usuarioApertura} a las ${caja.horaAperturaTexto}<c:if test="${not empty caja.horaCierreTexto}">; cerrada a las ${caja.horaCierreTexto}</c:if>.</p>
    <table>
        <tr><th>Concepto</th><th>Valor</th></tr>
        <tr><td>Base inicial</td><td>$<fmt:formatNumber value="${caja.baseInicial}" maxFractionDigits="0"/></td></tr>
        <tr><td>+ Ventas en efectivo del local</td><td>$<fmt:formatNumber value="${caja.ventasEfectivo}" maxFractionDigits="0"/></td></tr>
        <tr><td>+ Cobros contra entrega en efectivo</td><td>$<fmt:formatNumber value="${caja.cobrosEfectivo}" maxFractionDigits="0"/></td></tr>
        <tr><td>− Gastos en efectivo</td><td>$<fmt:formatNumber value="${caja.gastosEfectivo}" maxFractionDigits="0"/></td></tr>
        <tr><td>− Pagos a proveedores en efectivo</td><td>$<fmt:formatNumber value="${caja.pagosEfectivo}" maxFractionDigits="0"/></td></tr>
        <tr><td><b>Efectivo esperado</b></td><td><b>$<fmt:formatNumber value="${caja.efectivoEsperado}" maxFractionDigits="0"/></b></td></tr>
        <tr><td>Transferencias del día</td><td>$<fmt:formatNumber value="${caja.totalTransferencias}" maxFractionDigits="0"/></td></tr>
        <c:if test="${not empty caja.efectivoContado}">
        <tr><td>Efectivo contado</td><td>$<fmt:formatNumber value="${caja.efectivoContado}" maxFractionDigits="0"/></td></tr>
        <tr><td><b>Diferencia</b></td><td><b>$<fmt:formatNumber value="${caja.diferencia}" maxFractionDigits="0"/></b></td></tr>
        <tr><td>Observación</td><td><c:out value="${caja.observacion}"/></td></tr>
        </c:if>
    </table>
</div>
<c:if test="${caja.estado eq 'Abierta'}">
<div class="panel">
    <h3>Realizar cierre de caja diario</h3>
    <c:choose><c:when test="${rol eq 'Contabilidad y Finanzas' or rol eq 'Administrador'}">
    <form method="post" action="${pageContext.request.contextPath}/caja" class="grid">
        <input type="hidden" name="accion" value="cerrarCaja"><input type="hidden" name="idCaja" value="${caja.idCaja}">
        <div><label>Efectivo contado</label><input name="efectivoContado" required></div>
        <div><label>Observación (obligatoria si la diferencia supera $2.000)</label><input name="observacion" maxlength="200"></div>
        <div><button type="submit">Realizar cierre de caja</button></div>
    </form>
    </c:when><c:otherwise><p class="muted">El cierre lo realiza Contabilidad y Finanzas.</p></c:otherwise></c:choose>
</div>
</c:if>
</c:otherwise>
</c:choose>
<%@ include file="_pie.jspf" %>
