<%@ include file="_encabezado.jspf" %>
<h2>Interfaz despacho</h2>
<div class="panel">
    <h3>Asignar domiciliario</h3>
    <form method="post" action="${pageContext.request.contextPath}/despacho">
        <input type="hidden" name="accion" value="asignarDomiciliario">
        <div class="grid">
            <div>
                <label>Paquetes en zona de despacho</label>
                <table>
                    <tr><th></th><th>Paquete</th><th>Pedido</th><th>Dirección</th><th>Cobrar</th></tr>
                    <c:forEach var="p" items="${paquetes}">
                        <tr><td><input type="radio" name="idPaquete" value="${p.idPaquete}" style="width:auto"></td><td>${p.codigoRotulo}</td><td>${p.codigoPedido}</td>
                            <td><c:out value="${p.direccion}"/></td><td>$<fmt:formatNumber value="${p.valorCobrar}" maxFractionDigits="0"/></td></tr>
                    </c:forEach>
                    <c:if test="${empty paquetes}"><tr><td colspan="5" class="muted">No hay paquetes en la zona de despacho.</td></tr></c:if>
                </table>
            </div>
            <div>
                <label>Domiciliarios disponibles</label>
                <table>
                    <tr><th></th><th>Domiciliario</th><th>Entregas</th><th>Estado</th></tr>
                    <c:forEach var="d" items="${disponibles}">
                        <tr><td><input type="radio" name="idDomiciliario" value="${d.idDomiciliario}" style="width:auto"></td><td>${d.codigo} · <c:out value="${d.nombres}"/></td>
                            <td>${d.entregasActivas} de 4</td><td><span class="tag tg">${d.estado}</span></td></tr>
                    </c:forEach>
                    <c:if test="${empty disponibles}"><tr><td colspan="4" class="muted">No hay domiciliarios disponibles.</td></tr></c:if>
                </table>
            </div>
        </div>
        <p><button type="submit">Asignar domiciliario</button></p>
    </form>
</div>
<%@ include file="_pie.jspf" %>
