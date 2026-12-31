<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:page title="${notFound ? 'Page not found' : 'Something went wrong'}">
    <header class="app-bar"><div class="container"><span class="brand">ChatPal</span></div></header>
    <main class="container notice">
        <h1>${notFound ? "This page doesn't exist" : "Something went wrong"}</h1>
        <p>${notFound ? "The link may be mistyped or out of date." : "ChatPal couldn't finish that. Wait a moment and try again."}</p>
        <p><a href="/">Go to ChatPal</a></p>
    </main>
</t:page>
