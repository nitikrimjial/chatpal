<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:account-page title="Create your account" earlierMessage="Everyone else is in the group"
                latestMessage="We're just waiting for you" still="${not empty errors}">
    <div class="form-heading">
        <h1>Create your account</h1>
        <p>Already have one? <a href="/login">Log in</a></p>
    </div>
    <form method="post" action="/register" class="row g-3" novalidate>
        <input type="hidden" name="_csrf" value="${_csrf.token}">
        <div class="col-lg">
            <label class="form-label" for="displayName">Your name</label>
            <input class="form-control ${not empty errors.displayName ? 'is-invalid' : ''}" id="displayName" name="displayName"
                   value="<c:out value="${form.displayName}"/>" autocomplete="name" maxlength="60" aria-describedby="displayName-help"
                   <c:if test="${not empty errors.displayName}">aria-invalid="true"</c:if>>
            <t:field-help id="displayName-help" error="${errors.displayName}" hint="Friends see this in chats"/>
        </div>
        <div class="col-lg">
            <label class="form-label" for="username">Username</label>
            <input class="form-control ${not empty errors.username ? 'is-invalid' : ''}" id="username" name="username"
                   value="<c:out value="${form.username}"/>" autocomplete="username" autocapitalize="none" spellcheck="false"
                   maxlength="30" aria-describedby="username-help"
                   <c:if test="${not empty errors.username}">aria-invalid="true"</c:if>>
            <t:field-help id="username-help" error="${errors.username}" hint="Friends find you by this"/>
        </div>
        <div class="col-lg">
            <label class="form-label" for="password">Password</label>
            <div class="password-field">
                <input class="form-control ${not empty errors.password ? 'is-invalid' : ''}" id="password" name="password" type="password"
                       autocomplete="new-password" aria-describedby="password-help"
                       <c:if test="${not empty errors.password}">aria-invalid="true"</c:if>>
                <button type="button" class="show-password" aria-label="Show password" hidden>Show</button>
            </div>
            <t:field-help id="password-help" error="${errors.password}" hint="At least 8 characters"/>
        </div>
        <div class="col-lg-auto"><button class="btn btn-primary form-submit">Create account</button></div>
    </form>
</t:account-page>
