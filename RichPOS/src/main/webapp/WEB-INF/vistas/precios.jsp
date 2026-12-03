<%@ include file="_encabezado.jspf" %>
<h2>Interfaz precios</h2>
<c:set var="esAdmin" value="${sessionScope.usuario.rol eq 'Administrador'}"/>
<c:set var="esConta" value="${sessionScope.usuario.rol eq 'Contabilidad y Finanzas'}"/>

<div class="panel">
    <h3>Consultar costo por kilo</h3>
    <form method="get" action="${pageContext.request.contextPath}/precios" class="grid">
        <div><label>Desde</label><input type="date" name="costoDesde" value="${costoDesde}"></div>
        <div><label>Hasta</label><input type="date" name="costoHasta" value="${costoHasta}"></div>
        <div><button type="submit">Consultar</button></div>
    </form>
    <table style="margin-top:10px">
        <tr><th>Producto</th><th>Último costo</th><th>Costo promedio</th><th>Kg comprados</th><th>Precio vigente</th><th>Margen</th><th>Mínimo</th><th>Estado</th></tr>
        <c:forEach var="c" items="${costos}">
            <tr><td><c:out value="${c.nombreProducto}"/></td>
                <td><c:if test="${not empty c.ultimoCosto}">$<fmt:formatNumber value="${c.ultimoCosto}" maxFractionDigits="0"/></c:if></td>
                <td><c:choose><c:when test="${empty c.costoPromedio}"><span class="muted">Sin entradas</span></c:when>
                    <c:otherwise>$<fmt:formatNumber value="${c.costoPromedio}" maxFractionDigits="0"/></c:otherwise></c:choose></td>
                <td>${c.kilosEntrada}</td><td>$<fmt:formatNumber value="${c.precioVigente}" maxFractionDigits="0"/></td>
                <td><c:if test="${not empty c.margen}">${c.margen} %</c:if></td><td>${c.margenMinimo} %</td>
                <td><c:if test="${not empty c.margen}"><span class="tag ${c.margenBajo ? 'tr' : 'tg'}">${c.margenBajo ? 'Margen bajo' : 'Normal'}</span></c:if></td></tr>
        </c:forEach>
    </table>
</div>

<c:if test="${esAdmin}">
<div class="panel">
    <h3>Configurar margen mínimo</h3>
    <form method="post" action="${pageContext.request.contextPath}/precios" class="grid">
        <input type="hidden" name="accion" value="configurarMargen">
        <div><label>Producto</label><select name="idProducto"><c:forEach var="p" items="${productos}"><option value="${p.idProducto}"><c:out value="${p.nombre}"/> · mínimo actual ${p.margenMinimoPct} %</option></c:forEach></select></div>
        <div><label>Margen mínimo (%)</label><input name="margenMinimo" required placeholder="15,0"></div>
        <div><button type="submit">Guardar margen mínimo</button></div>
    </form>
</div>

<div class="panel">
    <h3>Registrar precio por kilo</h3>
    <form method="post" action="${pageContext.request.contextPath}/precios" class="grid">
        <input type="hidden" name="accion" value="registrarPrecio">
        <div><label>Producto</label><select name="idProducto"><c:forEach var="p" items="${productos}"><option value="${p.idProducto}"><c:out value="${p.nombre}"/> · vigente $<fmt:formatNumber value="${p.precioKg}" maxFractionDigits="0"/></option></c:forEach></select></div>
        <div><label>Precio por kilo (múltiplo de $100)</label><input name="precioKg" required></div>
        <div><label>Fecha de inicio</label><input type="date" name="fechaInicio" value="${hoy}" min="${hoy}" required></div>
        <div><button type="submit">Registrar precio</button></div>
    </form>
</div>

<div class="panel">
    <h3>Actualizar precio vigente · precios programados</h3>
    <table>
        <tr><th>Precio</th><th>Producto</th><th>Precio por kg</th><th>Costo ref.</th><th>Margen</th><th>Inicio</th><th>Acción</th></tr>
        <c:forEach var="p" items="${programados}">
            <tr><td>${p.codigo}</td><td><c:out value="${p.nombreProducto}"/></td><td>$<fmt:formatNumber value="${p.precioKg}" maxFractionDigits="0"/></td>
                <td><c:if test="${not empty p.costoRefKg}">$<fmt:formatNumber value="${p.costoRefKg}" maxFractionDigits="0"/></c:if></td>
                <td><c:if test="${not empty p.margenPct}">${p.margenPct} %</c:if></td><td>${p.fechaInicioTexto}</td>
                <td><form method="post" action="${pageContext.request.contextPath}/precios">
                    <input type="hidden" name="accion" value="actualizarVigente"><input type="hidden" name="idPrecio" value="${p.idPrecio}">
                    <button type="submit">Actualizar precio vigente</button></form></td></tr>
        </c:forEach>
        <c:if test="${empty programados}"><tr><td colspan="7" class="muted">No hay precios programados.</td></tr></c:if>
    </table>
</div>
</c:if>

<div class="panel">
    <h3>Consultar historial de precios</h3>
    <form method="get" action="${pageContext.request.contextPath}/precios" class="grid">
        <div><label>Producto</label><select name="histProducto"><c:forEach var="p" items="${productos}"><option value="${p.idProducto}" ${param.histProducto eq p.idProducto ? 'selected' : ''}><c:out value="${p.nombre}"/></option></c:forEach></select></div>
        <div><label>Desde</label><input type="date" name="histDesde" value="${empty param.histDesde ? '2026-01-01' : param.histDesde}"></div>
        <div><label>Hasta</label><input type="date" name="histHasta" value="${empty param.histHasta ? hoy : param.histHasta}"></div>
        <div><button type="submit">Consultar</button></div>
    </form>
    <c:if test="${not empty historial}">
    <table style="margin-top:10px">
        <tr><th>Precio</th><th>Precio por kg</th><th>Variación</th><th>Inicio</th><th>Fin</th><th>Costo ref.</th><th>Margen</th><th>Usuario</th><th>Estado</th></tr>
        <c:forEach var="h" items="${historial}">
            <tr><td>${h.codigo}</td><td>$<fmt:formatNumber value="${h.precioKg}" maxFractionDigits="0"/></td><td><c:if test="${not empty h.variacionPct}">${h.variacionPct} %</c:if></td>
                <td>${h.fechaInicioTexto}</td><td>${h.fechaFinTexto}</td>
                <td><c:if test="${not empty h.costoRefKg}">$<fmt:formatNumber value="${h.costoRefKg}" maxFractionDigits="0"/></c:if></td>
                <td><c:if test="${not empty h.margenPct}">${h.margenPct} %</c:if></td><td>${h.nombreUsuario}</td><td><span class="tag">${h.estado}</span></td></tr>
        </c:forEach>
    </table>
    </c:if>
</div>

<c:if test="${esAdmin}">
<div class="panel">
    <h3>Crear promoción</h3>
    <form method="post" action="${pageContext.request.contextPath}/precios" class="grid">
        <input type="hidden" name="accion" value="crearPromocion">
        <div><label>Nombre</label><input name="nombre" maxlength="60" required></div>
        <div><label>Producto</label><select name="idProducto"><c:forEach var="p" items="${productos}"><option value="${p.idProducto}"><c:out value="${p.nombre}"/></option></c:forEach></select></div>
        <div><label>Tipo de descuento</label><select name="tipo"><option>Porcentaje</option><option>Precio especial</option></select></div>
        <div><label>Valor (% o $ por kg)</label><input name="valor" required></div>
        <div><label>Peso mínimo por línea (kg)</label><input name="pesoMinimo" required></div>
        <div><label>Fecha de inicio</label><input type="date" name="fechaInicio" value="${hoy}" min="${hoy}" required></div>
        <div><label>Fecha de fin</label><input type="date" name="fechaFin" min="${hoy}" required></div>
        <div><button type="submit">Crear promoción</button></div>
    </form>
</div>
</c:if>

<div class="panel">
    <h3>Aprobar promoción · promociones pendientes</h3>
    <table>
        <tr><th>Promoción</th><th>Producto</th><th>Condición</th><th>Vigencia</th><th>Precio con descuento</th><th>Costo ref.</th><th>Margen / mínimo</th><th>Decisión</th></tr>
        <c:forEach var="p" items="${pendientes}">
            <tr><td>${p.codigo}<br><span class="muted"><c:out value="${p.nombre}"/></span></td><td><c:out value="${p.nombreProducto}"/></td><td>${p.condicion}</td><td>${p.vigencia}</td>
                <td>$<fmt:formatNumber value="${p.precioConDescuento}" maxFractionDigits="0"/></td>
                <td><c:choose><c:when test="${empty p.costoRef}"><span class="muted">Sin costo</span></c:when><c:otherwise>$<fmt:formatNumber value="${p.costoRef}" maxFractionDigits="0"/></c:otherwise></c:choose></td>
                <td><c:if test="${not empty p.margenConDescuento}"><span class="tag ${p.margenConDescuento lt p.margenMinimo ? 'tr' : 'tg'}">${p.margenConDescuento} %</span></c:if> / ${p.margenMinimo} %</td>
                <td><c:choose><c:when test="${esConta}">
                    <form method="post" action="${pageContext.request.contextPath}/precios">
                        <input type="hidden" name="accion" value="decidirPromocion"><input type="hidden" name="idPromocion" value="${p.idPromocion}">
                        <select name="decision"><option>Aprobar</option><option>Rechazar</option></select>
                        <input name="motivo" placeholder="Motivo (para rechazar)" maxlength="200">
                        <button type="submit">Registrar decisión</button></form></c:when>
                    <c:otherwise><span class="muted">La decide Contabilidad y Finanzas</span></c:otherwise></c:choose></td></tr>
        </c:forEach>
        <c:if test="${empty pendientes}"><tr><td colspan="8" class="muted">No hay promociones pendientes.</td></tr></c:if>
    </table>
    <h3 style="margin-top:14px">Promociones recientes</h3>
    <table>
        <tr><th>Promoción</th><th>Producto</th><th>Condición</th><th>Vigencia</th><th>Estado</th></tr>
        <c:forEach var="p" items="${promociones}">
            <tr><td>${p.codigo}</td><td><c:out value="${p.nombreProducto}"/></td><td>${p.condicion}</td><td>${p.vigencia}</td>
                <td><span class="tag ${p.estado eq 'Activa' ? 'tg' : (p.estado eq 'Rechazada' ? 'tr' : 'ty')}">${p.estado}</span>
                    <c:if test="${not empty p.motivoRechazo}"><span class="muted"><c:out value="${p.motivoRechazo}"/></span></c:if></td></tr>
        </c:forEach>
    </table>
</div>

<div class="panel">
    <h3>Publicar lista de precios · vista previa</h3>
    <table>
        <tr><th>Producto</th><th>Precio por kg</th><th>Promoción activa</th></tr>
        <c:forEach var="p" items="${vistaPrevia}">
            <tr><td><c:out value="${p.nombre}"/></td><td>$<fmt:formatNumber value="${p.precioKg}" maxFractionDigits="0"/></td>
                <td><c:if test="${not empty p.promocion}">${p.promocion.codigo}: ${p.promocion.condicion} ($<fmt:formatNumber value="${p.precioConDescuento}" maxFractionDigits="0"/>/kg)</c:if></td></tr>
        </c:forEach>
    </table>
    <c:if test="${esAdmin}">
    <form method="post" action="${pageContext.request.contextPath}/precios" class="grid" style="margin-top:10px">
        <input type="hidden" name="accion" value="publicarLista">
        <div><label>Observación para los clientes</label><input name="observacion" maxlength="200"></div>
        <div><button type="submit">Publicar lista de precios</button></div>
    </form>
    </c:if>
    <p class="muted">Lista publicada: <c:choose><c:when test="${empty listaPublicada}">ninguna.</c:when>
        <c:otherwise>${listaPublicada.codigo} del ${listaPublicada.fechaPublicacionTexto}.</c:otherwise></c:choose></p>
</div>
<%@ include file="_pie.jspf" %>
