<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:account-page title="Choose a new password">
    <p class="intro">If <strong><c:out value="${email}"/></strong> belongs to an account, we sent it a code. It works for 10 minutes.</p>
    <t:form-message error="${error}" note="${param.sent != null ? 'If there is an account, a new code is on its way.' : ''}"/>
    <form method="post" action="/reset" novalidate>
        <input type="hidden" name="_csrf" value="${_csrf.token}">
        <t:code-field value="${code}" wrong="${not empty error}" focus="${empty passwordError}"/>
        <t:field name="password" label="New password" type="password" autocomplete="new-password" error="${passwordError}"
                 hint="At least 10 characters" focus="${not empty passwordError}"/>
        <button class="btn btn-primary form-submit">Save password and log in</button>
    </form>
    <t:resend action="/reset/resend" wait="${resendIn}" startAgain="/forgot"/>
</t:account-page>
