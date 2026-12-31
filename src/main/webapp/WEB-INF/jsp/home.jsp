<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:page title="Chats">
    <header class="app-bar">
        <div class="container">
            <span class="brand">ChatPal</span>
            <form method="post" action="/logout">
                <input type="hidden" name="_csrf" value="${_csrf.token}">
                <button class="btn btn-outline-secondary">Log out</button>
            </form>
        </div>
    </header>
    <main class="container notice">
        <h1>Hi, <c:out value="${displayName}"/></h1>
        <p>You're logged in as <strong><c:out value="${username}"/></strong>. Your chats will appear here.</p>
    </main>
</t:page>
