<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:account-page title="Create your account">
    <t:form-message error="${error}"/>
    <t:google-button/>
    <form method="post" action="/register" novalidate>
        <input type="hidden" name="_csrf" value="${_csrf.token}">
        <t:field name="displayName" label="Your name" value="${form.displayName}" autocomplete="name" maxlength="60"
                 error="${errors.displayName}" hint="Friends see this in chats"/>
        <t:field name="email" label="Email" type="email" value="${form.email}" autocomplete="email" maxlength="254"
                 error="${errors.email}" hint="We'll send a code to check it. Other people can't see it"/>
        <t:field name="username" label="Username" value="${form.username}" autocomplete="username" maxlength="30"
                 error="${errors.username}" hint="Friends find you by this"/>
        <t:field name="password" label="Password" type="password" autocomplete="new-password"
                 error="${errors.password}" hint="At least 10 characters"/>
        <button class="btn btn-primary form-submit">Continue</button>
    </form>
    <p class="other-page">Already have an account? <a href="/login">Log in</a></p>
</t:account-page>
