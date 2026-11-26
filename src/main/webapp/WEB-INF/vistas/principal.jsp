<%@ include file="_encabezado.jspf" %>
<h2>Interfaz principal</h2>
<p class="muted">Seleccione la interfaz con la que va a trabajar. Solo se muestran las interfaces autorizadas para su rol.</p>
<div class="cards">
    <c:forEach var="i" items="${permitidas}">
        <a href="${pageContext.request.contextPath}/${i.key}">${i.value}</a>
    </c:forEach>
</div>
<%@ include file="_pie.jspf" %>
