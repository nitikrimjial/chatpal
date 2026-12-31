<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:account-page title="Log in" earlierMessage="Ravi is bringing the carrom board"
                latestMessage="Are we still on for Sunday?" still="${not empty error}">
    <div class="form-heading">
        <h1>Log in to reply</h1>
        <p>New to ChatPal? <a href="/register">Create an account</a></p>
    </div>
    <c:choose>
        <c:when test="${not empty error}"><p class="form-problem" id="problem" role="alert"><c:out value="${error}"/></p></c:when>
        <c:when test="${param.loggedout != null}"><p class="form-note" role="status">You're logged out.</p></c:when>
        <c:when test="${param.expired != null}"><p class="form-note" role="status">That page had expired, so nothing was sent. Try again.</p></c:when>
    </c:choose>
    <form method="post" action="/login" class="row g-3">
        <input type="hidden" name="_csrf" value="${_csrf.token}">
        <div class="col-md">
            <label class="form-label" for="username">Username</label>
            <input class="form-control ${not empty error ? 'is-invalid' : ''}" id="username" name="username" value="<c:out value="${username}"/>"
                   autocomplete="username" autocapitalize="none" spellcheck="false" maxlength="30" required
                   <c:if test="${not empty error}">aria-invalid="true" aria-describedby="problem"</c:if>>
        </div>
        <div class="col-md">
            <label class="form-label" for="password">Password</label>
            <div class="password-field">
                <input class="form-control ${not empty error ? 'is-invalid' : ''}" id="password" name="password" type="password"
                       autocomplete="current-password" required
                       <c:if test="${not empty error}">aria-invalid="true" aria-describedby="problem" autofocus</c:if>>
                <button type="button" class="show-password" aria-label="Show password" hidden>Show</button>
            </div>
        </div>
        <div class="col-md-auto"><button class="btn btn-primary form-submit">Log in</button></div>
    </form>
</t:account-page>
