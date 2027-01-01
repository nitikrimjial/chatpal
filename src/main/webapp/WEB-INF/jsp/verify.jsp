<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:account-page title="Check your email">
    <p class="intro">We sent a code to <strong><c:out value="${email}"/></strong>. It works for 10 minutes.</p>
    <t:form-message error="${error}" note="${param.sent != null ? 'A new code is on its way. The old one no longer works.' : ''}"/>
    <form method="post" action="/verify">
        <input type="hidden" name="_csrf" value="${_csrf.token}">
        <t:code-field wrong="${not empty error}" focus="${true}"/>
        <button class="btn btn-primary form-submit">Confirm email</button>
    </form>
    <t:resend action="/verify/resend" wait="${resendIn}" startAgain="${startAgain}"/>
</t:account-page>
