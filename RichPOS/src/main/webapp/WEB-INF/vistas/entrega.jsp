<%@ include file="_encabezado.jspf" %>
<h2>Interfaz entrega</h2>
<c:if test="${not empty domiciliario}"><p class="muted">${domiciliario.codigo} · <c:out value="${domiciliario.nombres}"/> · Estado: ${domiciliario.estado}</p></c:if>
<c:if test="${not empty domiciliario and empty entregas}"><div class="card">No tienes entregas asignadas.</div></c:if>
<c:forEach var="e" items="${entregas}">
    <div class="card">
        <b>${e.codigo}</b> <span class="tag ${e.estado eq 'En ruta' ? 'tb' : 'ty'}">${e.estado}</span><br>
        ${e.codigoRotulo} · ${e.codigoPedido}<br>
        <c:out value="${e.nombreCliente}"/> · Tel. ${e.telefonoCliente}<br>
        <c:out value="${e.direccion}"/><br>
        <b>${e.estadoPago eq 'Pagado' ? 'Pagado' : 'Cobrar: $'}<c:if test="${e.estadoPago ne 'Pagado'}"><fmt:formatNumber value="${e.valorCobrar}" maxFractionDigits="0"/> (contra entrega)</c:if></b>

        <c:if test="${e.estado eq 'Asignada'}">
            <form method="post" action="${pageContext.request.contextPath}/entrega">
                <input type="hidden" name="accion" value="despacharPedido"><input type="hidden" name="idEntrega" value="${e.idEntrega}">
                <button type="submit">Despachar pedido</button></form>
        </c:if>
        <c:if test="${e.estado eq 'En ruta'}">
            <c:if test="${e.estadoPago ne 'Pagado'}">
                <form method="post" action="${pageContext.request.contextPath}/entrega">
                    <input type="hidden" name="accion" value="registrarCobro"><input type="hidden" name="idEntrega" value="${e.idEntrega}">
                    <label>Medio de pago</label><select name="medioPago"><option>Efectivo</option><option>Transferencia</option></select>
                    <label>Valor recibido</label><input name="valorRecibido" required>
                    <label>Comprobante (transferencia)</label><input name="comprobante" maxlength="20">
                    <p><button type="submit">Registrar cobro</button></p></form>
            </c:if>
            <form method="post" action="${pageContext.request.contextPath}/entrega">
                <input type="hidden" name="accion" value="entregarPedido"><input type="hidden" name="idEntrega" value="${e.idEntrega}">
                <button type="submit">Entregar pedido</button></form>
            <form method="post" action="${pageContext.request.contextPath}/entrega">
                <input type="hidden" name="accion" value="registrarNovedad"><input type="hidden" name="idEntrega" value="${e.idEntrega}">
                <label>Tipo de novedad</label><select name="tipo"><option>Cliente ausente</option><option>Dirección incorrecta</option><option>Rechazo del producto</option><option>Otro</option></select>
                <label>Descripción</label><textarea name="descripcion" rows="2" maxlength="250"></textarea>
                <p><button type="submit" class="sec">Registrar novedad</button></p></form>
        </c:if>
    </div>
</c:forEach>
<%@ include file="_pie.jspf" %>
