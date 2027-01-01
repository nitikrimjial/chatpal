<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:choose>
    <c:when test="${param.loggedout != null}"><c:set var="note" value="You're logged out."/></c:when>
    <c:when test="${param.expired != null}"><c:set var="note" value="That page had expired, so nothing was sent. Try again."/></c:when>
    <c:when test="${param.google == 'cancelled'}"><c:set var="note" value="You didn't finish logging in with Google."/></c:when>
    <c:when test="${param.google == 'failed'}"><c:set var="problem" value="Logging in with Google didn't work. Try again, or use your password."/></c:when>
    <c:when test="${param.google == 'password'}"><c:set var="problem" value="That email already has a ChatPal account. Log in with its password instead."/></c:when>
</c:choose>
<t:account-page title="Log in">
    <t:form-message error="${empty error ? problem : error}" note="${note}"/>
    <t:google-button/>
    <form method="post" action="/login">
        <input type="hidden" name="_csrf" value="${_csrf.token}">
        <t:field name="username" label="Username or email" value="${username}" autocomplete="username" maxlength="254" wrong="${not empty error}"/>
        <t:field name="password" label="Password" type="password" autocomplete="current-password" wrong="${not empty error}" focus="${not empty error}"/>
        <p class="beside-field"><a href="/forgot">Forgot password?</a></p>
        <button class="btn btn-primary form-submit">Log in</button>
    </form>
    <p class="other-page">New to ChatPal? <a href="/register">Create an account</a></p>
</t:account-page>
