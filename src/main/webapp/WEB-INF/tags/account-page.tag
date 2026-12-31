<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="title" required="true" %>
<%@ attribute name="earlierMessage" required="true" %>
<%@ attribute name="latestMessage" required="true" %>
<%@ attribute name="still" type="java.lang.Boolean" description="True to skip the opening animation" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<%-- Login and register: a chat waiting for a reply, with the form where the message box would be. --%>
<t:page title="${title}">
    <div class="account-page${still ? '' : ' arriving'}">
        <header class="container account-header">
            <span class="brand">ChatPal</span>
            <p>Private and group chat with your friends</p>
        </header>
        <div class="container thread" aria-hidden="true">
            <div class="thread-row earlier"><span class="bubble"><c:out value="${earlierMessage}"/></span></div>
            <div class="thread-row latest"><span class="avatar">M</span><span class="bubble"><c:out value="${latestMessage}"/></span></div>
            <div class="thread-row mine"><span class="bubble dots"><i></i><i></i><i></i></span></div>
        </div>
        <main class="account-form">
            <div class="container"><jsp:doBody/></div>
        </main>
    </div>
    <script src="/js/accounts.js" defer></script>
</t:page>
