<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:page title="Chats" stylesheet="/css/chat.css">
<t:icons/>
<main class="chat-app" id="chat-app" data-user-id="${userId}" data-csrf="${_csrf.token}">
    <div class="connection" role="status"><p id="connection" hidden></p></div>
    <section class="chat-list" aria-labelledby="chats-heading">
        <header class="list-header">
            <h1 class="brand" id="chats-heading">ChatPal<span class="visually-hidden"> chats</span></h1>
            <button class="btn btn-primary with-icon" id="new-chat-button" type="button">
                <svg class="icon" aria-hidden="true"><use href="#icon-write"></use></svg>New chat
            </button>
        </header>
        <nav class="list-scroll" aria-label="Chats">
            <p class="list-note" id="list-note" role="status">Loading your chats…</p>
            <ul id="conversations"></ul>
        </nav>
        <footer class="list-footer">
            <p><strong><c:out value="${displayName}"/></strong><span><c:out value="${username}"/></span></p>
            <form method="post" action="/logout">
                <input type="hidden" name="_csrf" value="${_csrf.token}">
                <button class="btn btn-outline-secondary">Log out</button>
            </form>
        </footer>
    </section>

    <section class="conversation" aria-label="Open chat">
        <div class="nothing-open" id="nothing-open"><p>Choose a chat to read it here.</p></div>
        <div class="open-conversation" id="open-conversation" hidden>
            <header class="conversation-header">
                <a class="icon-button back" id="back" href="#" aria-label="Back to chats"><svg class="icon" aria-hidden="true"><use href="#icon-back"></use></svg></a>
                <span id="conversation-avatar"></span>
                <div class="conversation-names">
                    <h2 id="conversation-title" tabindex="-1"></h2>
                    <p id="conversation-status"></p>
                </div>
                <button class="btn btn-outline-secondary with-icon" id="group-button" type="button">
                    <svg class="icon" aria-hidden="true"><use href="#icon-people"></use></svg><span>Members</span>
                </button>
            </header>
            <div class="messages-scroll" id="messages-scroll" tabindex="0" role="region" aria-labelledby="conversation-title">
                <p class="messages-note" id="messages-note" role="status"></p>
                <ol class="messages" id="messages"></ol>
            </div>
            <div class="jump"><button class="btn btn-light with-icon" id="jump" type="button" hidden></button></div>
            <form class="composer" id="composer">
                <label class="visually-hidden" for="draft">Message</label>
                <textarea class="form-control" id="draft" rows="1" maxlength="2000" placeholder="Write a message" aria-describedby="draft-left"></textarea>
                <button class="btn btn-primary send" id="send" aria-label="Send"><svg class="icon" aria-hidden="true"><use href="#icon-send"></use></svg></button>
                <p id="draft-left" class="draft-left" role="status"></p>
            </form>
        </div>
    </section>
    <p class="visually-hidden" id="announcer" role="status"></p>
    <noscript><p class="needs-scripts">ChatPal needs JavaScript to show your chats. Turn it on in your browser, then reload this page.</p></noscript>
</main>

<t:dialog id="new-chat" title="New chat">
    <div class="panel-body">
        <t:people-search id="chat-search" label="Who do you want to talk to?"/>
        <p class="form-problem" id="new-chat-problem" role="alert" hidden></p>
    </div>
    <footer class="panel-footer"><button class="btn btn-outline-secondary" id="new-group-button" type="button">Create a group instead</button></footer>
</t:dialog>

<t:dialog id="new-group" title="New group">
    <form class="panel-body" id="new-group-form" novalidate>
        <div>
            <label class="form-label" for="group-name">Group name</label>
            <input class="form-control" id="group-name" maxlength="100" autocomplete="off">
        </div>
        <t:people-search id="group-search" label="Add people"/>
        <ul class="chosen" id="chosen" aria-label="People in the new group"></ul>
        <p class="form-problem" id="new-group-problem" role="alert" hidden></p>
    </form>
    <footer class="panel-footer"><button class="btn btn-primary" form="new-group-form">Create group</button></footer>
</t:dialog>

<t:dialog id="group" title="Members">
    <div class="panel-body">
        <form class="rename" id="rename-form" novalidate>
            <label class="form-label" for="new-name">Group name</label>
            <div class="rename-row">
                <input class="form-control" id="new-name" maxlength="100" autocomplete="off">
                <button class="btn btn-outline-secondary">Rename</button>
            </div>
        </form>
        <t:people-search id="member-search" label="Add people"/>
        <p class="form-problem" id="group-problem" role="alert" hidden></p>
        <ul class="people members" id="members" aria-label="Members"></ul>
    </div>
    <footer class="panel-footer"><button class="btn btn-outline-danger" id="leave-button" type="button">Leave group</button></footer>
</t:dialog>

<dialog id="confirm" class="panel panel-small" aria-labelledby="confirm-title" aria-describedby="confirm-text">
    <div class="panel-body"><h2 id="confirm-title">Are you sure?</h2><p id="confirm-text"></p></div>
    <form method="dialog" class="panel-footer">
        <button class="btn btn-outline-secondary" value="no">Cancel</button>
        <button class="btn btn-danger" value="yes" id="confirm-yes"></button>
    </form>
</dialog>

<script src="/webjars/stomp__stompjs/bundles/stomp.umd.min.js" defer></script>
<script src="/js/chat/main.js" type="module"></script>
</t:page>
