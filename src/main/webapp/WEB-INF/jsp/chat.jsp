<%@ page contentType="text/html;charset=UTF-8" session="false" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:page title="Chats" stylesheet="/css/chat.css" appearance="${appearance}">
<t:icons/>
<main class="chat-app" id="chat-app" data-user-id="${userId}" data-photo="${photoVersion}" data-csrf="${_csrf.token}">
    <div class="connection"><p id="connection" role="status" hidden></p><p id="problem" role="alert" hidden></p></div>
    <section class="chat-list" aria-labelledby="chats-heading">
        <header class="list-header">
            <h1 class="brand" id="chats-heading">ChatPal<span class="visually-hidden"> chats</span></h1>
            <button class="btn btn-primary with-icon" id="new-chat-button" type="button">
                <svg class="icon" aria-hidden="true"><use href="#icon-write"></use></svg>New chat
            </button>
        </header>
        <nav class="list-scroll" aria-label="Chats">
            <p class="list-note" id="list-note" role="status">Loading your chats…</p>
            <button class="archive-button" id="archive-close" type="button" hidden>
                <svg class="icon" aria-hidden="true"><use href="#icon-back"></use></svg>Archived chats<span class="visually-hidden">, back to your chats</span>
            </button>
            <ul id="conversations"></ul>
            <div id="archive-row"></div>
        </nav>
        <footer class="list-footer">
            <button class="me" id="me" type="button">
                <span id="me-face"></span>
                <span class="person-names"><strong id="me-name"><c:out value="${displayName}"/></strong><span><c:out value="${username}"/></span></span>
                <span class="visually-hidden">, your profile</span>
            </button>
            <form method="post" action="/logout">
                <input type="hidden" name="_csrf" value="${_csrf.token}">
                <button class="btn btn-outline-secondary">Log out</button>
            </form>
        </footer>
    </section>

    <section class="conversation" id="conversation" aria-label="Open chat">
        <div class="nothing-open" id="nothing-open"><p>Choose a chat to read it here.</p></div>
        <div class="open-conversation" id="open-conversation" hidden>
            <header class="conversation-header">
                <a class="icon-button back" id="back" href="#" aria-label="Back to chats"><svg class="icon" aria-hidden="true"><use href="#icon-back"></use></svg></a>
                <div class="conversation-person">
                    <span id="conversation-avatar"></span>
                    <div class="conversation-names">
                        <h2 id="conversation-title" tabindex="-1"><button class="name-button" id="title-button" type="button"></button></h2>
                        <p id="conversation-status"></p>
                    </div>
                </div>
                <button class="btn btn-outline-secondary with-icon" id="group-button" type="button">
                    <svg class="icon" aria-hidden="true"><use href="#icon-people"></use></svg><span>Members</span>
                </button>
                <button class="icon-button" id="chat-menu" type="button" aria-label="Chat options" aria-haspopup="menu" aria-expanded="false">
                    <svg class="icon" aria-hidden="true"><use href="#icon-more"></use></svg>
                </button>
            </header>
            <div class="messages-scroll" id="messages-scroll" tabindex="0" role="region" aria-labelledby="conversation-title">
                <p class="messages-note" id="messages-note" role="status"></p>
                <ol class="messages" id="messages"></ol>
            </div>
            <div class="jump"><button class="btn btn-light with-icon" id="jump" type="button" hidden></button></div>
            <form class="composer" id="composer">
                <div class="editing" id="editing" hidden>
                    <p id="editing-note"></p>
                    <button class="text-button" id="stop-editing" type="button">Cancel</button>
                </div>
                <label class="visually-hidden" for="draft">Message</label>
                <textarea class="form-control" id="draft" rows="1" maxlength="2000" placeholder="Write a message" aria-describedby="draft-left"></textarea>
                <button class="btn btn-primary send" id="send" aria-label="Send"><svg class="icon" aria-hidden="true"><use href="#icon-send"></use></svg></button>
                <p id="draft-left" class="draft-left" role="status"></p>
            </form>
            <div class="blocked-note" id="blocked-note" hidden>
                <p id="blocked-note-text"></p>
                <button class="btn btn-outline-secondary" id="unblock" type="button">Unblock</button>
            </div>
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

<t:dialog id="person" title="Profile">
    <div class="panel-body">
        <p class="profile-note" role="status"></p>
        <div class="profile-details">
            <div class="profile-top">
                <span id="person-face"></span>
                <h3 id="person-name" dir="auto"></h3>
                <p id="person-username"></p>
            </div>
            <p id="person-blocked" hidden>You blocked this person. You can't message each other until you unblock them.</p>
            <p class="profile-about" id="person-about" dir="auto"></p>
            <ul class="profile-links" id="person-links" aria-label="Links"></ul>
            <form id="nickname-form" novalidate>
                <label class="form-label" for="nickname">Your name for them</label>
                <div class="rename-row">
                    <input class="form-control" id="nickname" maxlength="60" autocomplete="off" aria-describedby="nickname-help">
                    <button class="btn btn-outline-secondary">Save</button>
                </div>
                <p class="field-help" id="nickname-help">Only you see this. It also adds them to your contacts.</p>
            </form>
            <p class="form-problem" id="person-problem" role="alert" hidden></p>
            <div class="profile-actions">
                <button class="text-button" id="person-contact" type="button"></button>
                <button class="text-button" id="person-block" type="button"></button>
                <button class="text-button" id="person-report" type="button">Report</button>
            </div>
        </div>
    </div>
    <footer class="panel-footer profile-details"><button class="btn btn-primary" id="person-message" type="button">Message</button></footer>
</t:dialog>

<t:dialog id="own-profile" title="Your profile">
    <form class="panel-body" id="own-form" novalidate>
        <p class="profile-note" role="status"></p>
        <div class="profile-details">
            <div class="own-photo">
                <span id="own-face"></span>
                <div>
                    <button class="btn btn-outline-secondary" id="own-photo" type="button"></button>
                    <button class="text-button" id="own-photo-remove" type="button">Remove photo</button>
                </div>
                <input type="file" id="own-photo-file" accept="image/*" hidden>
            </div>
            <div>
                <label class="form-label" for="own-name">Name</label>
                <input class="form-control" id="own-name" maxlength="60" autocomplete="name" aria-describedby="own-name-help">
                <p class="field-help" id="own-name-help">People find you by your username, <strong id="own-username"></strong>. It can't be changed.</p>
            </div>
            <div>
                <label class="form-label" for="own-about">About me</label>
                <textarea class="form-control" id="own-about" rows="3" maxlength="200" aria-describedby="own-about-left"></textarea>
                <p class="field-help" id="own-about-left" role="status"></p>
            </div>
            <fieldset>
                <legend class="form-label">Links</legend>
                <ul class="own-links" id="own-links"></ul>
                <button class="text-button" id="own-add-link" type="button">Add a link</button>
            </fieldset>
            <p class="field-help">Anyone with a ChatPal account can see your profile, but never your email.</p>
            <button class="text-button" id="own-appearance" type="button">Appearance</button>
            <button class="text-button" id="own-blocked" type="button"></button>
            <p class="form-problem" id="own-problem" role="alert" hidden></p>
        </div>
    </form>
    <footer class="panel-footer profile-details"><button class="btn btn-primary" form="own-form">Save profile</button></footer>
</t:dialog>

<t:dialog id="appearance" title="Appearance">
    <form class="panel-body" id="appearance-form">
        <fieldset>
            <legend class="form-label">Brightness</legend>
            <div class="brightness">
                <label><input class="form-check-input" type="radio" name="brightness" value="LIGHT">Light</label>
                <label><input class="form-check-input" type="radio" name="brightness" value="DARK">Dark</label>
                <label><input class="form-check-input" type="radio" name="brightness" value="DEVICE">Like my device</label>
            </div>
        </fieldset>
        <fieldset>
            <legend class="form-label">Colours</legend>
            <t:theme-choices name="app-theme"/>
        </fieldset>
        <p class="form-problem" role="alert" hidden></p>
        <p class="field-help">Only you see this. You can give a single chat its own colours in its menu.</p>
    </form>
</t:dialog>

<t:dialog id="chat-theme" title="Chat theme">
    <form class="panel-body">
        <fieldset aria-labelledby="chat-theme-title">
            <t:theme-choices name="chat-theme" sameAsApp="true"/>
        </fieldset>
        <p class="form-problem" role="alert" hidden></p>
        <p class="field-help">Only you see this.</p>
    </form>
</t:dialog>

<t:dialog id="photo-editor" title="Move and zoom">
    <div class="panel-body">
        <div class="photo-frame">
            <canvas id="photo-view" width="512" height="512" tabindex="0" role="img" aria-label="Your photo. Move it with the arrow keys."></canvas>
        </div>
        <div>
            <label class="form-label" for="photo-zoom">Zoom</label>
            <input class="form-range" id="photo-zoom" type="range" min="1" step="0.01">
        </div>
        <p class="form-problem" id="photo-problem" role="alert" hidden></p>
    </div>
    <footer class="panel-footer"><button class="btn btn-primary" id="photo-save" type="button">Use this photo</button></footer>
</t:dialog>

<t:dialog id="blocked" title="People you blocked">
    <div class="panel-body">
        <p id="blocked-none">You haven't blocked anyone.</p>
        <ul class="people" id="blocked-list" aria-labelledby="blocked-title"></ul>
        <p class="form-problem" id="blocked-problem" role="alert" hidden></p>
    </div>
</t:dialog>

<t:dialog id="report" title="Report">
    <form class="panel-body" id="report-form" novalidate>
        <fieldset class="reasons">
            <legend class="form-label">What's wrong?</legend>
            <label><input class="form-check-input" type="radio" name="reason" value="SPAM">Spam</label>
            <label><input class="form-check-input" type="radio" name="reason" value="ABUSE">Abuse or threats</label>
            <label><input class="form-check-input" type="radio" name="reason" value="IMPERSONATION">Pretending to be someone else</label>
            <label><input class="form-check-input" type="radio" name="reason" value="OTHER">Something else</label>
        </fieldset>
        <div>
            <label class="form-label" for="report-note">Anything to add? (optional)</label>
            <textarea class="form-control" id="report-note" name="note" rows="3" maxlength="500"></textarea>
        </div>
        <p class="field-help">The person who runs ChatPal gets this by email, with your name. Your messages aren't included.</p>
        <p class="form-problem" id="report-problem" role="alert" hidden></p>
    </form>
    <footer class="panel-footer"><button class="btn btn-danger" form="report-form">Send report</button></footer>
</t:dialog>

<t:dialog id="export" title="Export chat">
    <div class="panel-body">
        <p id="export-note" role="status"></p>
        <p class="form-problem" id="export-problem" role="alert" hidden></p>
    </div>
    <form method="dialog" class="panel-footer"><button class="btn btn-outline-secondary">Cancel</button></form>
</t:dialog>

<div id="menu" class="chat-popup" role="menu" popover="manual"></div>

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
