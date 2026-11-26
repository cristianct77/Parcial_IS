<%@ include file="_encabezado.jspf" %>
<h2>Interfaz abastecimiento</h2>

<div class="panel">
    <h3>Generar orden de compra</h3>
    <form method="post" action="${pageContext.request.contextPath}/abastecimiento" class="grid">
        <input type="hidden" name="accion" value="generarOrden">
        <div><label>Proveedor</label><select name="idProveedor"><c:forEach var="p" items="${proveedores}"><option value="${p.idProveedor}"><c:out value="${p.razonSocial}"/> · ${p.nit}</option></c:forEach></select></div>
        <div><label>Valor total</label><input name="valorTotal" required></div>
        <div><button type="submit">Generar orden</button></div>
    </form>
</div>

<div class="panel">
    <h3>Recibir lote · órdenes por recibir</h3>
    <form method="post" action="${pageContext.request.contextPath}/abastecimiento" class="grid">
        <input type="hidden" name="accion" value="recibirLote">
        <div><label>Orden</label><select name="idOrden">
            <c:forEach var="o" items="${porRecibir}"><option value="${o.idOrden}">${o.codigo} · <c:out value="${o.razonSocial}"/> · ${o.estado}</option></c:forEach></select></div>
        <div><label>Número de factura</label><input name="numeroFactura" maxlength="20" required></div>
        <div><label>Fecha y hora de llegada</label><input name="fechaLlegada" type="datetime-local" required></div>
        <div><label>Temperatura del vehículo (°C)</label><input name="temperaturaVehiculo" required></div>
        <div><button type="submit">Recibir lote</button></div>
    </form>
    <c:if test="${empty porRecibir}"><p class="muted">No hay órdenes Enviadas o Aprobadas por recibir.</p></c:if>
</div>

<div class="panel">
    <h3>Verificar frescura del lote · lotes recibidos</h3>
    <c:forEach var="l" items="${recibidos}">
        <form method="post" action="${pageContext.request.contextPath}/abastecimiento" class="grid" style="margin-bottom:10px">
            <input type="hidden" name="accion" value="verificarFrescura"><input type="hidden" name="idLote" value="${l.idLote}">
            <div><label>Lote</label><b>${l.codigo}</b> · ${l.codigoOrden}</div>
            <div><label>Temperatura (°C)</label><input name="temperatura" required></div>
            <div><label>Color</label><select name="color"><option>Rosado uniforme</option><option>Pálido</option><option>Con manchas</option></select></div>
            <div><label>Olor</label><select name="olor"><option>Normal</option><option>Anormal</option></select></div>
            <div><button type="submit">Verificar frescura</button></div>
        </form>
    </c:forEach>
    <c:if test="${empty recibidos}"><p class="muted">No hay lotes pendientes de verificación.</p></c:if>
</div>

<div class="panel">
    <h3>Pesar mercancía · lotes aceptados</h3>
    <c:forEach var="l" items="${aceptados}">
        <form method="post" action="${pageContext.request.contextPath}/abastecimiento" style="margin-bottom:12px">
            <input type="hidden" name="accion" value="pesarMercancia"><input type="hidden" name="idLote" value="${l.idLote}">
            <b>${l.codigo}</b> · ${l.codigoOrden}
            <table><tr><th>Producto</th><th>Peso en báscula (kg)</th></tr>
                <c:forEach var="p" items="${productos}"><tr><td><c:out value="${p.nombre}"/></td><td><input name="peso_${p.idProducto}" placeholder="0,00"></td></tr></c:forEach>
            </table>
            <p><button type="submit">Registrar pesos</button></p>
        </form>
    </c:forEach>
    <c:if test="${empty aceptados}"><p class="muted">No hay lotes aceptados pendientes de pesaje.</p></c:if>
</div>

<div class="panel">
    <h3>Registrar merma</h3>
    <form method="post" action="${pageContext.request.contextPath}/abastecimiento" class="grid">
        <input type="hidden" name="accion" value="registrarMerma">
        <div><label>Producto</label><select name="idProducto"><c:forEach var="p" items="${productos}"><option value="${p.idProducto}"><c:out value="${p.nombre}"/> · ${p.stockActualKg} kg</option></c:forEach></select></div>
        <div><label>Lote (opcional)</label><select name="idLote"><option value="">—</option><c:forEach var="l" items="${lotes}"><option value="${l.idLote}">${l.codigo}</option></c:forEach></select></div>
        <div><label>Peso perdido (kg)</label><input name="pesoKg" required></div>
        <div><label>Motivo</label><select name="motivo"><option>Deterioro</option><option>Vencimiento</option><option>Sustitución de pieza</option><option>Otro</option></select></div>
        <div><label>Descripción (obligatoria si es Otro)</label><input name="descripcion" maxlength="200"></div>
        <div><button type="submit">Registrar merma</button></div>
    </form>
    <table style="margin-top:10px">
        <tr><th>Merma</th><th>Producto</th><th>Peso</th><th>Motivo</th><th>Estado</th></tr>
        <c:forEach var="m" items="${mermas}"><tr><td>${m.idMerma}</td><td><c:out value="${m.nombreProducto}"/></td><td>${m.pesoKg} kg</td><td>${m.motivo}</td>
            <td><span class="tag ${m.estado eq 'Pendiente' ? 'ty' : 'tg'}">${m.estado}</span></td></tr></c:forEach>
    </table>
</div>

<div class="panel">
    <h3>Órdenes y lotes recientes</h3>
    <table>
        <tr><th>Orden</th><th>Proveedor</th><th>Valor</th><th>Estado</th></tr>
        <c:forEach var="o" items="${ordenes}"><tr><td>${o.codigo}</td><td><c:out value="${o.razonSocial}"/></td><td>$<fmt:formatNumber value="${o.valorTotal}" maxFractionDigits="0"/></td><td>${o.estado}</td></tr></c:forEach>
    </table>
    <table style="margin-top:10px">
        <tr><th>Lote</th><th>Orden</th><th>Factura</th><th>Temp. recepción</th><th>Estado</th></tr>
        <c:forEach var="l" items="${lotes}"><tr><td>${l.codigo}</td><td>${l.codigoOrden}</td><td>${l.numeroFactura}</td><td>${l.temperaturaRecepcion}</td><td><span class="tag">${l.estado}</span></td></tr></c:forEach>
    </table>
</div>
<%@ include file="_pie.jspf" %>
