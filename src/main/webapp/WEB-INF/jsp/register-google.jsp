<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:account-page title="Choose your username">
    <p class="intro">You're signing up with <strong><c:out value="${email}"/></strong></p>
    <form method="post" action="/register/google" novalidate>
        <input type="hidden" name="_csrf" value="${_csrf.token}">
        <t:field name="displayName" label="Your name" value="${form.displayName}" autocomplete="name" maxlength="60"
                 error="${errors.displayName}" hint="Friends see this in chats"/>
        <t:field name="username" label="Username" value="${form.username}" autocomplete="username" maxlength="30"
                 error="${errors.username}" hint="Friends find you by this"/>
        <button class="btn btn-primary form-submit">Create account</button>
    </form>
    <p class="other-page"><a href="/login">Use another account</a></p>
</t:account-page>
