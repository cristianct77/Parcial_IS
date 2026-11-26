<%@ include file="_encabezado.jspf" %>
<h2>Interfaz preparación</h2>

<c:if test="${not empty paqueteRotulo}">
    <div class="panel">
        <h3>Rótulo para imprimir</h3>
        <div class="rotulo">
            <div style="font-size:17px;font-weight:bold">${paqueteRotulo.codigoRotulo}</div>
            <div>Pedido: ${paqueteRotulo.codigoPedido}</div>
            <div style="margin-top:6px"><b>Contacto:</b> <c:out value="${paqueteRotulo.nombreCliente}"/></div>
            <div><b>Dirección:</b> <c:out value="${empty paqueteRotulo.direccion ? 'Recoge en local' : paqueteRotulo.direccion}"/></div>
            <div><b>Teléfono:</b> ${paqueteRotulo.telefonoCliente}</div>
            <div style="margin-top:6px"><b>Pago:</b> ${paqueteRotulo.estadoPago eq 'Pagado' ? 'Pagado' : 'Contra entrega'}</div>
            <div style="font-size:16px;margin-top:4px"><b>Valor a cobrar: $<fmt:formatNumber value="${paqueteRotulo.valorCobrar}" maxFractionDigits="0"/></b></div>
        </div>
        <p><button type="button" onclick="window.print()">Imprimir rótulo</button></p>
    </div>
</c:if>

<div class="panel">
    <h3>Recibir comanda · comandas generadas</h3>
    <table>
        <tr><th>Comanda</th><th>Pedido</th><th>Cliente</th><th>Hora</th><th>Acción</th></tr>
        <c:forEach var="c" items="${generadas}">
            <tr><td>${c.consecutivo}</td><td>${c.codigoPedido}</td><td><c:out value="${c.nombreCliente}"/></td>
                <td>${fn:substring(fn:substringAfter(c.fechaGeneracion, 'T'), 0, 5)}</td>
                <td><form method="post" action="${pageContext.request.contextPath}/preparacion">
                    <input type="hidden" name="accion" value="recibirComanda"><input type="hidden" name="idComanda" value="${c.idComanda}">
                    <button type="submit">Recibir comanda</button></form></td></tr>
        </c:forEach>
        <c:if test="${empty generadas}"><tr><td colspan="5" class="muted">No hay comandas generadas.</td></tr></c:if>
    </table>
</div>

<c:forEach var="c" items="${enPreparacion}">
    <div class="panel">
        <h3>${c.consecutivo} · ${c.codigoPedido} · En preparación (responsable ${c.responsable})</h3>
        <p class="muted">Detalle del pedido:
            <c:forEach var="d" items="${c.detalle}" varStatus="s"><c:out value="${d.nombreProducto}"/> ${d.pesoKg} kg<c:if test="${not s.last}">, </c:if></c:forEach></p>
        <form method="post" action="${pageContext.request.contextPath}/preparacion" class="grid">
            <input type="hidden" name="accion" value="seleccionarPresas"><input type="hidden" name="idComanda" value="${c.idComanda}">
            <div><label>Producto</label><select name="idProducto"><c:forEach var="p" items="${productos}"><option value="${p.idProducto}"><c:out value="${p.nombre}"/></option></c:forEach></select></div>
            <div><label>Cantidad de presas</label><input name="cantidad" required></div>
            <div><button type="submit">Seleccionar presas</button></div>
        </form>
        <table style="margin-top:10px">
            <tr><th>Corte</th><th>Producto</th><th>Temperatura</th><th>Estado</th><th>Verificar calidad y temperatura</th></tr>
            <c:forEach var="k" items="${cortes[c.idComanda]}">
                <tr><td>${k.idCorte}</td><td><c:out value="${k.nombreProducto}"/></td><td>${k.temperatura}</td>
                    <td><span class="tag ${k.estado eq 'Conforme' ? 'tg' : (k.estado eq 'No conforme' ? 'tr' : 'ty')}">${k.estado}</span></td>
                    <td><c:if test="${k.estado ne 'Conforme'}"><form method="post" action="${pageContext.request.contextPath}/preparacion">
                        <input type="hidden" name="accion" value="verificarCalidad"><input type="hidden" name="idCorte" value="${k.idCorte}">
                        <input name="temperatura" placeholder="°C" size="5"><button type="submit">Verificar</button></form></c:if></td></tr>
            </c:forEach>
        </table>
        <form method="post" action="${pageContext.request.contextPath}/preparacion" class="grid" style="margin-top:10px">
            <input type="hidden" name="accion" value="empacar"><input type="hidden" name="idPedido" value="${c.idPedido}">
            <div><label>Tipo de empaque</label><select name="tipoEmpaque"><option>Bandeja</option><option>Bolsa</option></select></div>
            <div><button type="submit">Empacar y sellar producto</button></div>
        </form>
    </div>
</c:forEach>

<div class="panel">
    <h3>Rotular paquete · paquetes empacados</h3>
    <table>
        <tr><th>Paquete</th><th>Pedido</th><th>Empaque</th><th>Entrega</th><th>Estado</th><th>Acción</th></tr>
        <c:forEach var="p" items="${empacados}">
            <tr><td>${p.idPaquete}</td><td>${p.codigoPedido}</td><td>${p.tipoEmpaque}</td><td>${p.metodoEntrega}</td><td><span class="tag tg">${p.estado}</span></td>
                <td><form method="post" action="${pageContext.request.contextPath}/preparacion">
                    <input type="hidden" name="accion" value="rotular"><input type="hidden" name="idPaquete" value="${p.idPaquete}">
                    <button type="submit">Generar rótulo</button></form></td></tr>
        </c:forEach>
        <c:if test="${empty empacados}"><tr><td colspan="6" class="muted">No hay paquetes empacados pendientes de rótulo.</td></tr></c:if>
    </table>
</div>

<div class="panel">
    <h3>Registrar salida de inventario · paquetes sin salida registrada</h3>
    <table>
        <tr><th>Paquete</th><th>Pedido</th><th>Estado</th><th>Acción</th></tr>
        <c:forEach var="p" items="${sinSalida}">
            <tr><td>${p.idPaquete}</td><td>${p.codigoPedido}</td><td>${p.estado}</td>
                <td><form method="post" action="${pageContext.request.contextPath}/preparacion">
                    <input type="hidden" name="accion" value="registrarSalida"><input type="hidden" name="idPaquete" value="${p.idPaquete}">
                    <button type="submit">Registrar salida</button></form></td></tr>
        </c:forEach>
        <c:if test="${empty sinSalida}"><tr><td colspan="4" class="muted">No hay paquetes pendientes de salida.</td></tr></c:if>
    </table>
</div>
<%@ include file="_pie.jspf" %>
