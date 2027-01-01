<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:account-page title="Forgot your password?">
    <p class="intro">Enter the email of your account. We'll send a code that lets you choose a new password.</p>
    <t:form-message error="${error}"/>
    <form method="post" action="/forgot" novalidate>
        <input type="hidden" name="_csrf" value="${_csrf.token}">
        <t:field name="email" label="Email" type="email" value="${email}" autocomplete="email" maxlength="254" error="${emailError}"/>
        <button class="btn btn-primary form-submit">Send code</button>
    </form>
    <p class="other-page"><a href="/login">Back to log in</a></p>
</t:account-page>
