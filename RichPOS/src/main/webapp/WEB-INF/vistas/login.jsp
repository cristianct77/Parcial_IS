<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>RichPOS · Inicio de sesión</title>
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/estilos.css"></head>
<body>
<div class="top"><b>RichPOS · Pollería Rich</b><span>Inicio de sesión</span></div>
<div class="login panel">
    <h3>Inicio de sesión</h3>
    <c:if test="${not empty error}"><div class="error"><c:out value="${error}"/></div></c:if>
    <form method="post" action="${pageContext.request.contextPath}/login">
        <label>Usuario</label><input name="usuario" required autofocus>
        <label style="margin-top:10px">Contraseña</label><input name="contrasena" type="password" required>
        <div style="margin-top:14px"><button type="submit">Ingresar</button></div>
    </form>
</div>
</body>
</html>
