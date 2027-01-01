<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="title" required="true" %>
<%@ attribute name="stylesheet" description="Styles only this page needs" %>
<%@ attribute name="appearance" type="com.chatpal.user.Appearance" description="The look someone chose. Without it, the page can't have themes" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en"<c:if test="${not empty appearance}"> data-brightness="${appearance.brightness}" data-theme="${appearance.theme}"</c:if>>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1, interactive-widget=resizes-content">
    <title><c:out value="${title}"/> | ChatPal</title>
    <link rel="icon" href="/favicon.svg" type="image/svg+xml">
    <link rel="stylesheet" href="/webjars/bootstrap/css/bootstrap.min.css">
    <link rel="stylesheet" href="/css/fonts.css">
    <link rel="stylesheet" href="/css/chatpal.css">
    <c:if test="${not empty appearance}"><link rel="stylesheet" href="/css/themes.css"><meta name="theme-color" id="browser-colour" content=""></c:if>
    <c:if test="${not empty stylesheet}"><link rel="stylesheet" href="${stylesheet}"></c:if>
</head>
<body>
<jsp:doBody/>
</body>
</html>
