<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="title" required="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<%-- Pages about accounts. They are laid out like ChatPal itself: the form takes the place of the chat list, next to a
     conversation drawn with the styles of the real one. --%>
<t:page title="${title}" stylesheet="/css/chat.css">
<t:icons/>
<div class="account-page">
    <main class="account-pane">
        <p class="brand">ChatPal</p>
        <div class="account-form">
            <h1><c:out value="${title}"/></h1>
            <jsp:doBody/>
        </div>
        <p class="privacy-link"><a href="/privacy">Privacy</a></p>
    </main>
    <div class="conversation sample" aria-hidden="true">
        <div class="conversation-header">
            <span class="face is-group tone-1">S</span>
            <div class="conversation-names"><p class="sample-title">Sunday carrom</p><p>Meera, Ravi, Kabir and you</p></div>
        </div>
        <div class="messages-scroll">
            <ol class="messages">
                <li class="message first last"><span class="side"><span class="face face-small tone-2">M</span></span>
                    <div class="message-bubble"><div class="message-sender">Meera</div><span class="message-text">Are we still on for Sunday?</span><span class="message-meta">6:42 pm</span></div></li>
                <li class="message mine first"><div class="message-bubble"><span class="message-text">Yes! My place at 4</span><span class="message-meta">6:43 pm<svg class="icon"><use href="#icon-read"></use></svg></span></div></li>
                <li class="message mine last"><div class="message-bubble"><span class="message-text">Can someone bring a board? Mine lost two coins</span><span class="message-meta">6:43 pm<svg class="icon"><use href="#icon-read"></use></svg></span></div></li>
                <li class="message first"><span class="side"></span>
                    <div class="message-bubble"><div class="message-sender">Ravi</div><span class="message-text">I'll bring ours</span><span class="message-meta">6:45 pm</span></div></li>
                <li class="message last"><span class="side"><span class="face face-small tone-3">R</span></span>
                    <div class="message-bubble"><span class="message-text">And samosas, if Kabir promises not to eat them all this time</span><span class="message-meta">6:45 pm</span></div></li>
                <li class="message first last"><span class="side"><span class="face face-small tone-4">K</span></span>
                    <div class="message-bubble typing-dots"><i></i><i></i><i></i></div></li>
            </ol>
        </div>
    </div>
</div>
<script src="/js/accounts.js" defer></script>
</t:page>
