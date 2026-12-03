<%@ include file="_encabezado.jspf" %>
<h2>Interfaz pedidos</h2>

<div class="panel">
    <h3>Registrar pedido</h3>
    <form method="post" action="${pageContext.request.contextPath}/pedidos">
        <input type="hidden" name="accion" value="registrarPedido">
        <div class="grid">
            <div><label>Cliente</label>
                <select name="idCliente" required>
                    <option value="">Seleccione…</option>
                    <c:forEach var="cl" items="${clientes}"><option value="${cl.idCliente}"><c:out value="${cl.nombre}"/> · ${cl.telefono}</option></c:forEach>
                </select></div>
            <div><label>Método de entrega</label>
                <select name="metodoEntrega"><option>Domicilio</option><option>Local</option></select></div>
            <div><label>Dirección de entrega</label><input name="direccion" maxlength="120"></div>
            <div><label>Pago</label>
                <select name="estadoPago"><option value="Pendiente">Pendiente (contra entrega)</option><option value="Pagado">Pagado</option></select></div>
            <div><label>Medio de pago (si está pagado)</label>
                <select name="medioPago"><option value="">—</option><option>Efectivo</option><option>Transferencia</option></select></div>
        </div>
        <table class="lineas" style="margin-top:12px">
            <tr><th>Producto</th><th>Peso real (kg)</th></tr>
            <c:forEach begin="1" end="4">
                <tr><td><select name="idProducto"><option value="">—</option>
                    <c:forEach var="p" items="${productos}"><option value="${p.idProducto}"><c:out value="${p.nombre}"/> · $<fmt:formatNumber value="${p.precioKg}" maxFractionDigits="0"/>/kg · ${p.stockActualKg} kg</option></c:forEach>
                </select></td><td><input name="pesoKg" placeholder="0,00"></td></tr>
            </c:forEach>
        </table>
        <p class="muted">Al registrar, el sistema verifica la disponibilidad de cada producto y calcula el total con el peso real y el precio vigente.</p>
        <button type="submit">Registrar pedido</button>
    </form>
</div>

<div class="panel">
    <h3>Registrar cliente</h3>
    <form method="post" action="${pageContext.request.contextPath}/pedidos" class="grid">
        <input type="hidden" name="accion" value="registrarCliente">
        <div><label>Nombre</label><input name="nombre" maxlength="80" required></div>
        <div><label>Tipo de persona</label><select name="tipoPersona"><option>Natural</option><option>Jurídica</option></select></div>
        <div><label>Teléfono</label><input name="telefono" maxlength="10" required></div>
        <div><label>Dirección</label><input name="direccion" maxlength="120"></div>
        <div><button type="submit" class="sec">Registrar cliente</button></div>
    </form>
</div>

<div class="panel">
    <h3>Consultar precios vigentes</h3>
    <table>
        <tr><th>Producto</th><th>Precio por kg</th><th>Vigente desde</th><th>Promoción activa</th><th>Precio con descuento</th></tr>
        <c:forEach var="p" items="${preciosVigentes}">
            <tr><td><c:out value="${p.nombre}"/></td><td>$<fmt:formatNumber value="${p.precioKg}" maxFractionDigits="0"/></td>
                <td>${p.fechaVigencia}</td>
                <td><c:if test="${not empty p.promocion}"><span class="tag tg">${p.promocion.codigo}</span> ${p.promocion.condicion}</c:if></td>
                <td><c:if test="${not empty p.promocion}">$<fmt:formatNumber value="${p.precioConDescuento}" maxFractionDigits="0"/></c:if></td></tr>
        </c:forEach>
    </table>
</div>

<div class="panel">
    <h3>Aplicar promoción al pedido · pedidos registrados pendientes de pago</h3>
    <table>
        <tr><th>Pedido</th><th>Cliente</th><th>Total</th><th>Acción</th></tr>
        <c:forEach var="p" items="${pedidosModificables}">
            <tr><td>${p.codigo}</td><td><c:out value="${p.nombreCliente}"/></td><td>$<fmt:formatNumber value="${p.total}" maxFractionDigits="0"/></td>
                <td><form method="post" action="${pageContext.request.contextPath}/pedidos">
                    <input type="hidden" name="accion" value="aplicarPromocion"><input type="hidden" name="idPedido" value="${p.idPedido}">
                    <button type="submit" class="sec">Aplicar promoción</button></form></td></tr>
        </c:forEach>
        <c:if test="${empty pedidosModificables}"><tr><td colspan="4" class="muted">No hay pedidos que admitan promociones.</td></tr></c:if>
    </table>
</div>

<div class="panel">
    <h3>Generar comanda · pedidos registrados con total calculado</h3>
    <table>
        <tr><th>Pedido</th><th>Cliente</th><th>Entrega</th><th>Total</th><th>Pago</th><th>Estado</th><th>Acción</th></tr>
        <c:forEach var="p" items="${pedidosRegistrados}">
            <tr><td>${p.codigo}</td><td><c:out value="${p.nombreCliente}"/></td><td>${p.metodoEntrega}</td>
                <td>$<fmt:formatNumber value="${p.total}" maxFractionDigits="0"/></td><td>${p.estadoPago}</td>
                <td><span class="tag tb">${p.estado}</span></td>
                <td><form method="post" action="${pageContext.request.contextPath}/pedidos">
                    <input type="hidden" name="accion" value="generarComanda"><input type="hidden" name="idPedido" value="${p.idPedido}">
                    <button type="submit">Generar comanda</button></form></td></tr>
        </c:forEach>
        <c:if test="${empty pedidosRegistrados}"><tr><td colspan="7" class="muted">No hay pedidos registrados pendientes de comanda.</td></tr></c:if>
    </table>
</div>

<div class="panel">
    <h3>Novedades de entrega abiertas</h3>
    <table>
        <tr><th>Entrega</th><th>Pedido</th><th>Tipo</th><th>Descripción</th><th>Fecha</th></tr>
        <c:forEach var="n" items="${novedades}">
            <tr><td>${n.codigoEntrega}</td><td>${n.codigoPedido}</td><td>${n.tipo}</td><td><c:out value="${n.descripcion}"/></td>
                <td>${fn:replace(fn:substring(n.fechaNovedad, 0, 16), 'T', ' ')}</td></tr>
        </c:forEach>
        <c:if test="${empty novedades}"><tr><td colspan="5" class="muted">Sin novedades abiertas.</td></tr></c:if>
    </table>
</div>

<div class="panel">
    <h3>Pedidos recientes</h3>
    <table>
        <tr><th>Pedido</th><th>Cliente</th><th>Fecha</th><th>Total</th><th>Pago</th><th>Estado</th></tr>
        <c:forEach var="p" items="${recientes}">
            <tr><td>${p.codigo}</td><td><c:out value="${p.nombreCliente}"/></td><td>${fn:replace(fn:substring(p.fecha, 0, 16), 'T', ' ')}</td>
                <td>$<fmt:formatNumber value="${p.total}" maxFractionDigits="0"/></td><td>${p.estadoPago}</td><td><span class="tag">${p.estado}</span></td></tr>
        </c:forEach>
    </table>
</div>
<%@ include file="_pie.jspf" %>
