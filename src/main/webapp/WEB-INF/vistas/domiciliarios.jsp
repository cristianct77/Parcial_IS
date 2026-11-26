<%@ include file="_encabezado.jspf" %>
<h2>Interfaz domiciliarios</h2>
<div class="panel">
    <h3>Registrar domiciliario</h3>
    <form method="post" action="${pageContext.request.contextPath}/domiciliarios" class="grid">
        <input type="hidden" name="accion" value="registrarDomiciliario">
        <div><label>Documento</label><input name="documento" maxlength="10" required></div>
        <div><label>Nombres y apellidos</label><input name="nombres" maxlength="80" required></div>
        <div><label>Teléfono</label><input name="telefono" maxlength="10" required></div>
        <div><label>Tipo de vehículo</label><select name="tipoVehiculo"><option>Moto</option><option>Bicicleta</option></select></div>
        <div><label>Placa (obligatoria en moto)</label><input name="placa" maxlength="6"></div>
        <div><button type="submit">Registrar domiciliario</button></div>
    </form>
</div>
<div class="panel">
    <h3>Domiciliarios registrados</h3>
    <table>
        <tr><th>Código</th><th>Nombre</th><th>Documento</th><th>Vehículo</th><th>Teléfono</th><th>Entregas activas</th><th>Estado</th></tr>
        <c:forEach var="d" items="${domiciliarios}">
            <tr><td>${d.codigo}</td><td><c:out value="${d.nombres}"/></td><td>${d.documento}</td><td>${d.tipoVehiculo} ${d.placa}</td><td>${d.telefono}</td>
                <td>${d.entregasActivas}</td><td><span class="tag ${d.estado eq 'Disponible' ? 'tg' : 'ty'}">${d.estado}</span></td></tr>
        </c:forEach>
    </table>
</div>
<%@ include file="_pie.jspf" %>
