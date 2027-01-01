<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:account-page title="Add your email">
    <p class="intro">You'll need it to get back in if you forget your password. Other people can't see it.</p>
    <t:form-message error="${error}"/>
    <form method="post" action="/add-email" novalidate>
        <input type="hidden" name="_csrf" value="${_csrf.token}">
        <t:field name="email" label="Email" type="email" value="${email}" autocomplete="email" maxlength="254" error="${emailError}"/>
        <t:field name="password" label="Your current password" type="password" autocomplete="current-password" error="${passwordError}"/>
        <button class="btn btn-primary form-submit">Send code</button>
    </form>
    <p class="other-page"><a href="/">Not now</a></p>
</t:account-page>
