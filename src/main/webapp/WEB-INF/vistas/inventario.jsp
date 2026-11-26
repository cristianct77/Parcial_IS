<%@ include file="_encabezado.jspf" %>
<h2>Interfaz inventario y finanzas</h2>

<div class="panel">
    <h3>Consultar stock</h3>
    <form method="get" action="${pageContext.request.contextPath}/inventario" class="grid">
        <div><label>Nombre</label><input name="nombre" value="<c:out value='${param.nombre}'/>"></div>
        <div><label>Estado</label><select name="estado">
            <c:forEach var="s" items="${['Todos','Normal','Bajo','Agotado']}"><option ${param.estado eq s ? 'selected' : ''}>${s}</option></c:forEach></select></div>
        <div><button type="submit">Consultar</button></div>
    </form>
    <table style="margin-top:10px">
        <tr><th>Producto</th><th>Stock (kg)</th><th>Mínimo (kg)</th><th>Último movimiento</th><th>Estado</th></tr>
        <c:forEach var="p" items="${stock}">
            <tr><td><c:out value="${p.nombre}"/></td><td>${p.stockActualKg}</td><td>${p.stockMinimoKg}</td><td>${fn:replace(fn:substring(p.fechaUltimoMov, 0, 16), 'T', ' ')}</td>
                <td><span class="tag ${p.estadoStock eq 'Normal' ? 'tg' : (p.estadoStock eq 'Bajo' ? 'ty' : 'tr')}">${p.estadoStock}</span></td></tr>
        </c:forEach>
        <c:if test="${empty stock}"><tr><td colspan="5" class="muted">No hay productos para el filtro indicado.</td></tr></c:if>
    </table>
</div>

<div class="panel">
    <h3>Consultar alertas de stock bajo</h3>
    <table>
        <tr><th>Alerta</th><th>Producto</th><th>Stock</th><th>Mínimo</th><th>Sugerido comprar</th></tr>
        <c:forEach var="a" items="${alertas}">
            <tr><td>ALR-${a.idAlerta}</td><td><c:out value="${a.nombreProducto}"/></td><td>${a.stockDetectado}</td><td>${a.stockMinimo}</td><td>${a.cantidadSugerida} kg</td></tr>
        </c:forEach>
        <c:if test="${empty alertas}"><tr><td colspan="5" class="muted">No hay productos por debajo del mínimo.</td></tr></c:if>
    </table>
</div>

<c:if test="${sessionScope.usuario.rol eq 'Administrador'}">
<div class="panel">
    <h3>Configurar stock mínimo</h3>
    <form method="post" action="${pageContext.request.contextPath}/inventario" class="grid">
        <input type="hidden" name="accion" value="configurarMinimo">
        <div><label>Producto</label><select name="idProducto"><c:forEach var="p" items="${productos}"><option value="${p.idProducto}"><c:out value="${p.nombre}"/> · stock ${p.stockActualKg} · mín. ${p.stockMinimoKg}</option></c:forEach></select></div>
        <div><label>Nuevo stock mínimo (kg)</label><input name="stockMinimo" required></div>
        <div><button type="submit">Guardar stock mínimo</button></div>
    </form>
</div>
</c:if>

<div class="panel">
    <h3>Aprobar orden de compra</h3>
    <table>
        <tr><th>Orden</th><th>Proveedor</th><th>Valor</th><th>Acción</th></tr>
        <c:forEach var="o" items="${ordenesGeneradas}">
            <tr><td>${o.codigo}</td><td><c:out value="${o.razonSocial}"/></td><td>$<fmt:formatNumber value="${o.valorTotal}" maxFractionDigits="0"/></td>
                <td><form method="post" action="${pageContext.request.contextPath}/inventario"><input type="hidden" name="accion" value="aprobarOrden">
                    <input type="hidden" name="idOrden" value="${o.idOrden}"><button type="submit">Aprobar orden</button></form></td></tr>
        </c:forEach>
        <c:if test="${empty ordenesGeneradas}"><tr><td colspan="4" class="muted">No hay órdenes pendientes de aprobación.</td></tr></c:if>
    </table>
</div>

<div class="panel">
    <h3>Contrastar factura · lotes pesados</h3>
    <c:if test="${not empty diferencias}">
        <table style="margin-bottom:10px">
            <tr><th>Producto</th><th>Kg facturados</th><th>Kg pesados</th><th>Diferencia</th><th>Valor diferencia</th><th>Resultado</th></tr>
            <c:forEach var="x" items="${diferencias}">
                <tr><td><c:out value="${x.producto}"/></td><td>${x.kilosFacturados}</td><td>${x.kilosPesados}</td><td><fmt:formatNumber value="${x.porcentaje}" type="percent" maxFractionDigits="1"/></td>
                    <td>$<fmt:formatNumber value="${x.valor}" maxFractionDigits="0"/></td><td><span class="tag ${x.dentroTolerancia ? 'tg' : 'tr'}">${x.dentroTolerancia ? 'OK' : 'Diferencia'}</span></td></tr>
            </c:forEach>
        </table>
    </c:if>
    <c:forEach var="l" items="${sinFactura}">
        <form method="post" action="${pageContext.request.contextPath}/inventario" style="margin-bottom:12px">
            <input type="hidden" name="accion" value="contrastarFactura"><input type="hidden" name="idLote" value="${l.idLote}">
            <b>${l.codigo}</b> · ${l.codigoOrden}
            <div class="grid"><div><label>Número de factura</label><input name="numeroFactura" value="${l.numeroFactura}" required></div></div>
            <table><tr><th>Producto</th><th>Kg pesados</th><th>Kg facturados</th><th>Valor por kg</th></tr>
                <c:forEach var="d" items="${detalles[l.idLote]}">
                    <tr><td><c:out value="${d.nombreProducto}"/></td><td>${d.pesoKg}</td><td><input name="kg_${d.idProducto}" required></td><td><input name="valor_${d.idProducto}" required></td></tr>
                </c:forEach></table>
            <p><button type="submit">Contrastar factura</button></p>
        </form>
    </c:forEach>
    <c:if test="${empty sinFactura}"><p class="muted">No hay lotes pesados pendientes de factura.</p></c:if>
</div>

<div class="panel">
    <h3>Registrar entrada de inventario · lotes con factura conciliada</h3>
    <table>
        <tr><th>Lote</th><th>Orden</th><th>Factura</th><th>Acción</th></tr>
        <c:forEach var="l" items="${conciliados}">
            <tr><td>${l.codigo}</td><td>${l.codigoOrden}</td><td>${l.numeroFactura}</td>
                <td><form method="post" action="${pageContext.request.contextPath}/inventario"><input type="hidden" name="accion" value="registrarEntrada">
                    <input type="hidden" name="idLote" value="${l.idLote}"><button type="submit">Registrar entrada</button></form></td></tr>
        </c:forEach>
        <c:if test="${empty conciliados}"><tr><td colspan="4" class="muted">No hay lotes conciliados pendientes de ingreso.</td></tr></c:if>
    </table>
</div>
<%@ include file="_pie.jspf" %>
