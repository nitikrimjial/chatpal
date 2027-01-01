// The chat page: draws the list and the open conversation, and keeps both up to date.

import { createApi } from "./api.js";
import { createAppearance } from "./appearance.js";
import { element, face, hidden, icon, setText, showItems } from "./dom.js";
import { clockTime, dayLabel, lastSeen, listTime, plural } from "./format.js";
import { connectLive } from "./live.js";
import { createPanels } from "./panels.js";
import { People } from "./people.js";
import { createProfiles } from "./profiles.js";
import { threadRows } from "./rows.js";
import { ChatState } from "./state.js";
import { createTools } from "./tools.js";

const PAGE = 30;
const MAX_PAGE = 100;
const MAX_LENGTH = 2000;
const TYPING_EVERY = 2000;
const NO_ANSWER_AFTER = 15_000;
const TRY_AGAIN_AFTER = 5000;
const LONG_PRESS = 500;
const PROBLEM_LASTS = 8000;

const byId = id => document.getElementById(id);
const app = byId("chat-app");
const myId = Number(app.dataset.userId);
const api = createApi(app.dataset.csrf);
const state = new ChatState(myId);
const people = new People(myId);
const draft = byId("draft");
const scroller = byId("messages-scroll");

let openId = null;
let firstUnread = null;
let listLoaded = false;
let listProblem = "";
let listNews = "";
let threadProblem = "";
let atBottom = true;
// Whether the open conversation has been scrolled to where reading starts.
let placed = false;
let cameFromList = false;
let lastTypingSent = 0;
let typingTimer;
let problemTimer;
// My message that is being edited in the message box, or null.
let editing = null;
let savingEdit = false;
let showingArchive = false;
// Messages may have been edited or deleted while there was no connection.
let recheckMessages = false;
let loadingOlder = false;
let refreshing = null;
let refreshAgain = false;
let eventsWhileLoading = null;
const loading = new Map();
const catchingUp = new Set();
const drafts = new Map();

function showConversation(conversation) {
    state.putConversation(conversation);
    location.hash = `chat-${conversation.id}`;
    draw();
}

const appearance = createAppearance({ api, state, draw, showProblem });

const profiles = createProfiles({
    api, people, announce,
    onAppearance: appearance.openApp,
    onOpen: showConversation,
    onMe: showMe,
    /** A block also changes what the server tells about chats, so those are loaded again. */
    onPeople: (reload = false) => reload ? refreshEverything() : draw(),
});

const panels = createPanels({
    api, people, state, myId,
    onPerson: profiles.openPerson,
    onOpen: showConversation,
    onChanged(conversation) {
        state.putConversation(conversation);
        draw();
    },
    onLeft: removeConversation,
});

const tools = createTools({
    api, people, state, myId, draw, announce, showProblem,
    onEdit: startEditing,
    onTheme: appearance.openChat,
    onLeave: panels.leave,
    onRemoved: removeConversation,
});

// Logging in as someone else in another tab replaces the login of this one too.
try {
    localStorage.setItem("chatpal-user", myId);
    window.addEventListener("storage", ({ key, newValue }) => {
        if (key === "chatpal-user" && newValue !== String(myId)) {
            location.reload();
        }
    });
} catch {
    // The browser does not let pages store anything.
}

const live = connectLive({
    async onUp() {
        showConnection("");
        recheckMessages = true;
        await refreshEverything();
    },
    onDown: () => showConnection(listLoaded ? "Connection lost. Trying to reconnect…" : "Connecting…"),
    onEvent: handle,
    // Finds out whether the login has run out. If so, this leads to the login page.
    beforeRetry: () => api.conversations().catch(() => {}),
});

// ---- Loading ----

/** Done once everything is at least as new as it was when this was called. */
function refreshEverything() {
    refreshAgain = true;
    refreshing ??= (async () => {
        while (refreshAgain) {
            refreshAgain = false;
            await loadEverything();
        }
        refreshing = null;
    })();
    return refreshing;
}

async function loadEverything() {
    const wasOpen = openId;
    const hadUnread = state.unread(openId) > 0;
    eventsWhileLoading = [];
    try {
        const [list, contacts, blocked] = await Promise.all([api.conversations(), api.contacts(), api.blocks()]);
        people.load(contacts, blocked);
        state.unsavedReads(list).forEach(read => live.send("read", read));
        state.setConversations(list, eventsWhileLoading);
        appearance.chatsLoaded();
        listLoaded = true;
        listProblem = "";
    } catch (problem) {
        listProblem = problem.message;
        // Without a connection, the next one refreshes everything.
        setTimeout(() => live.connected && refreshEverything(), TRY_AGAIN_AFTER);
    } finally {
        eventsWhileLoading = null;
    }
    if (!listProblem) {
        state.closeThreadsExcept(openId);
        if (openId !== null && openId === wasOpen && !hadUnread) {
            firstUnread = state.firstUnread(openId);
        }
    }
    followAddress();
    draw();
    if (openId !== null && openId === wasOpen) {
        if (recheckMessages) {
            await recheckThread(openId);
        }
        await loadThread(openId);
    }
}

/** Loads the messages we already have again, to see how they are now. */
async function recheckThread(id) {
    const thread = state.thread(id);
    if (!thread || thread.messages.length === 0) {
        recheckMessages = false;
        return;
    }
    const newest = state.newestLoaded(id);
    const fresh = [];
    let after = thread.messages[0].seq - 1;
    try {
        while (after < newest) {
            const page = await api.messages(id, { afterSeq: after, limit: MAX_PAGE });
            if (page.length === 0) {
                break;
            }
            fresh.push(...page);
            after = page.at(-1).seq;
        }
    } catch {
        // The next connection tries again.
        return;
    }
    if (state.thread(id) === thread) {
        state.refreshThread(id, fresh);
        recheckMessages = false;
        draw();
    }
}

/** Loads the latest messages of a conversation, or only the missing ones if we already have some. */
function loadThread(id) {
    if (!loading.has(id)) {
        loading.set(id, loadMissing(id).finally(() => loading.delete(id)));
    }
    return loading.get(id);
}

async function loadMissing(id) {
    if (!state.thread(id)) {
        const limit = Math.min(MAX_PAGE, Math.max(PAGE, state.unread(id) + 10));
        let problemNow = "";
        try {
            const messages = await api.messages(id, { limit });
            if (state.get(id)) {
                state.openThread(id, messages, limit);
            }
        } catch (problem) {
            problemNow = problem.message;
            setTimeout(() => id === openId && !state.thread(id) && loadThread(id), TRY_AGAIN_AFTER);
        }
        if (id === openId) {
            threadProblem = problemNow;
        }
    }
    await catchUp(id);
    state.settleArrived(id);
    if (id === openId) {
        draw();
        startReading();
    }
}

/** Loads the messages after the newest one we have, until none are missing. */
async function catchUp(id) {
    if (catchingUp.has(id)) {
        return;
    }
    catchingUp.add(id);
    try {
        while (state.thread(id) && state.newestLoaded(id) < state.get(id).lastSeq) {
            const newer = await api.messages(id, { afterSeq: state.newestLoaded(id), limit: MAX_PAGE });
            if (newer.length === 0 || !state.thread(id)) {
                break;
            }
            state.addNewer(id, newer);
            draw();
        }
    } catch {
        // The next message or reconnection tries again.
    } finally {
        catchingUp.delete(id);
    }
}

async function loadOlder() {
    const id = openId;
    const thread = state.thread(id);
    if (loadingOlder || !thread || thread.atStart) {
        return;
    }
    loadingOlder = true;
    try {
        const older = await api.messages(id, { beforeSeq: thread.messages[0].seq, limit: PAGE });
        if (state.thread(id) === thread) {
            state.addOlder(id, older);
        }
        if (id === openId) {
            const fromBottom = scroller.scrollHeight - scroller.scrollTop;
            drawThread();
            scroller.scrollTop = scroller.scrollHeight - fromBottom;
        }
    } catch {
        // Scrolling again tries again.
        return;
    } finally {
        loadingOlder = false;
    }
    if (id === openId && scroller.scrollTop < 200) {
        loadOlder();
    }
}

// ---- Which conversation is open. The address decides, so going back and reloading work. ----

window.addEventListener("hashchange", followAddress);

function followAddress() {
    if (!listLoaded) {
        return;
    }
    const wanted = Number(/^#chat-(\d+)$/.exec(location.hash)?.[1] ?? NaN);
    if (state.get(wanted)) {
        if (wanted !== openId) {
            open(wanted);
        }
        return;
    }
    if (location.hash) {
        history.replaceState(null, "", location.pathname);
    }
    if (openId !== null) {
        close();
    }
}

async function open(id) {
    stopEditing();
    keepDraft();
    cameFromList = openId === null && listLoaded && cameFromList;
    openId = id;
    listNews = "";
    threadProblem = "";
    firstUnread = state.firstUnread(id);
    // With unread messages, start at the first of them. They only count as read once the end is reached.
    atBottom = firstUnread === null;
    placed = false;
    draft.value = drafts.get(id) ?? "";
    fitDraft();
    byId("messages").replaceChildren();
    draw();
    focusOnConversation();

    await loadThread(id);
}

/** Once the messages are there, goes to the first unread one. */
function startReading() {
    if (placed || !state.thread(openId)) {
        return;
    }
    if (!atBottom) {
        const line = scroller.querySelector(".unread-line");
        // Without a line, the first unread message is further back than what was loaded.
        scroller.scrollTop = line ? line.offsetTop - scroller.offsetTop - 16 : 0;
    }
    placed = true;
    noticeScroll();
}

/** On a touch screen, focusing the message box would bring up the keyboard over the messages. */
function focusOnConversation() {
    (matchMedia("(pointer: fine)").matches ? draft : byId("conversation-title")).focus();
}

function close() {
    stopEditing();
    keepDraft();
    const left = openId;
    openId = null;
    draw();
    byId("conversations").querySelector(`[href="#chat-${left}"]`)?.focus();
}

function removeConversation(id) {
    if (id === openId) {
        stopEditing();
    }
    state.remove(id);
    drafts.delete(id);
    if (id === openId) {
        openId = null;
        history.replaceState(null, "", location.pathname);
    }
    draw();
}

byId("conversations").addEventListener("click", () => {
    cameFromList = true;
});

byId("back").addEventListener("click", event => {
    event.preventDefault();
    if (cameFromList) {
        history.back();
    } else {
        history.replaceState(null, "", location.pathname);
        followAddress();
    }
});

// ---- Live events ----

function handle({ type, data }) {
    eventsWhileLoading?.push({ type, data });
    switch (type) {
        case "MESSAGE":
            receive(data);
            break;
        case "MESSAGE_CHANGED":
            state.applyChange(data);
            if (editing?.id === data.id && data.deleted) {
                stopEditing();
            }
            break;
        case "READ":
            state.applyRead(data);
            break;
        case "TYPING":
            state.applyTyping(data, Date.now());
            break;
        case "PRESENCE":
            state.applyPresence(data);
            break;
        case "PROFILE":
            state.applyProfile(data);
            people.applyProfile(data);
            if (data.userId === myId) {
                showMe(data);
            }
            break;
        case "PEOPLE":
            refreshEverything();
            break;
        case "APPEARANCE":
            appearance.appChanged(data);
            break;
        case "CONVERSATION":
            state.putConversation(data);
            appearance.chatChanged(data.id);
            break;
        case "CONVERSATION_REMOVED": {
            const gone = state.get(data.conversationId);
            // A private chat only goes away because I deleted it.
            if (data.conversationId === openId && gone?.type === "GROUP") {
                listNews = `You are no longer in ${gone.title}.`;
            }
            removeConversation(data.conversationId);
            break;
        }
        case "ERROR":
            state.failPending(data.clientId, `Not sent. ${data.detail}`);
            announce(`Not sent. ${data.detail}`);
            break;
    }
    draw();
}

function receive(event) {
    const { message } = event;
    const id = message.conversationId;
    const hadUnread = state.unread(id) > 0;
    const result = state.applyMessage(event);
    if (result === "unknown") {
        // Someone just started a private chat with us.
        refreshEverything();
    } else if (result === "gap") {
        catchUp(id).then(markRead);
    }
    if (id !== openId) {
        return;
    }
    if (!hadUnread) {
        firstUnread = atBottom && !document.hidden ? null : state.firstUnread(id);
    }
    if (!state.thread(id)) {
        loadThread(id);
    }
    if (message.senderId !== myId) {
        announce(`${people.nameOf(message.senderId, message.senderName)}: ${message.content}`);
    }
}

/** Tells the others we have read everything, but only once the newest message is really on the screen. */
function markRead() {
    if (openId === null || document.hidden || !atBottom || state.unread(openId) === 0) {
        return;
    }
    const seq = state.newestLoaded(openId);
    if (seq > state.member(openId, myId).lastReadSeq && live.send("read", { conversationId: openId, seq })) {
        state.applyRead({ conversationId: openId, userId: myId, lastReadSeq: seq });
        drawList();
        drawJump();
    }
}

document.addEventListener("visibilitychange", () => {
    if (!document.hidden) {
        draw();
        markRead();
    }
});

// ---- Writing ----

byId("composer").addEventListener("submit", event => {
    event.preventDefault();
    const content = draft.value.trim();
    if (editing) {
        saveEdit(content);
        return;
    }
    if (!content || !live.connected) {
        return;
    }
    draft.value = "";
    fitDraft();
    firstUnread = null;
    atBottom = true;
    lastTypingSent = 0;
    sendMessage(content);
    draft.focus();
});

/** Puts one of my messages into the message box, in place of what I was writing. */
function startEditing(message) {
    keepDraft();
    editing = message;
    draft.value = message.content;
    showEditing("Editing your message");
    draft.focus();
}

/** Brings back what I was writing before. */
function stopEditing() {
    if (editing) {
        editing = null;
        draft.value = drafts.get(openId) ?? "";
        showEditing("");
    }
}

function showEditing(text) {
    byId("editing").hidden = !editing;
    byId("editing-note").textContent = text;
    byId("send").setAttribute("aria-label", editing ? "Save" : "Send");
    fitDraft();
}

async function saveEdit(content) {
    const message = editing;
    if (!content || savingEdit) {
        return;
    }
    savingEdit = true;
    try {
        if (content !== message.content) {
            await api.editMessage(message.id, content);
            state.applyChange({ ...message, content, editedAt: new Date().toISOString() });
        }
        if (editing === message) {
            stopEditing();
            draft.focus();
        }
        draw();
    } catch (problem) {
        if (editing === message) {
            showEditing(problem.message);
        }
        announce(problem.message);
    } finally {
        savingEdit = false;
    }
}

byId("stop-editing").addEventListener("click", () => {
    stopEditing();
    draft.focus();
});

function sendMessage(content) {
    const id = openId;
    // crypto.randomUUID only exists on secure pages, which a phone on the local network does not get.
    const clientId = Array.from(crypto.getRandomValues(new Uint8Array(12)), byte => byte.toString(16).padStart(2, "0")).join("");
    state.addPending(id, clientId, content);
    live.send("message.send", { conversationId: id, content, clientId });
    setTimeout(() => {
        if (state.pending(id).some(waiting => waiting.clientId === clientId && !waiting.problem)) {
            const problem = "ChatPal didn't confirm this message, so it may not have been sent.";
            state.failPending(clientId, problem);
            announce(problem);
            draw();
        }
    }, NO_ANSWER_AFTER);
    draw();
}

draft.addEventListener("keydown", event => {
    if (event.key === "Escape" && editing) {
        stopEditing();
    }
    // On a touch keyboard, Enter starts a new line and the button sends.
    if (event.key === "Enter" && !event.shiftKey && !event.isComposing && matchMedia("(pointer: fine)").matches) {
        event.preventDefault();
        byId("composer").requestSubmit();
    }
});

draft.addEventListener("input", () => {
    fitDraft();
    if (!editing && draft.value.trim() && Date.now() - lastTypingSent > TYPING_EVERY) {
        lastTypingSent = Date.now();
        live.send("typing", { conversationId: openId });
    }
});

function fitDraft() {
    draft.style.height = "auto";
    draft.style.height = `${draft.scrollHeight + draft.offsetHeight - draft.clientHeight}px`;
    draft.style.overflowY = draft.scrollHeight > draft.clientHeight + 1 ? "auto" : "hidden";
    const left = MAX_LENGTH - draft.value.length;
    byId("draft-left").textContent = left <= 200 ? `${plural(left, "character", "characters")} left` : "";
    drawSend();
}

function keepDraft() {
    if (openId !== null && !editing) {
        drafts.set(openId, draft.value);
    }
}

// ---- Scrolling ----

scroller.addEventListener("scroll", noticeScroll, { passive: true });

function noticeScroll() {
    // Emptying the list also scrolls it, which says nothing about what has been read.
    if (!placed) {
        return;
    }
    atBottom = scroller.scrollHeight - scroller.scrollTop - scroller.clientHeight < 40;
    if (scroller.scrollTop < 200) {
        loadOlder();
    }
    drawJump();
    markRead();
}

byId("jump").addEventListener("click", () => {
    scroller.scrollTop = scroller.scrollHeight;
    noticeScroll();
    focusOnConversation();
});

// Keep the newest message in view when the message box grows or a keyboard opens.
new ResizeObserver(() => {
    if (atBottom) {
        scroller.scrollTop = scroller.scrollHeight;
    }
}).observe(scroller);

// ---- Drawing ----

function draw() {
    drawList();
    drawConversation();
    panels.refresh();
    // Nothing tells us when someone stops typing, so look again until nobody is.
    clearTimeout(typingTimer);
    if (state.someoneIsTyping(Date.now())) {
        typingTimer = setTimeout(draw, 500);
    }
}

function drawList() {
    const now = Date.now();
    const archivedCount = state.sorted(true).length;
    showingArchive &&= archivedCount > 0;
    const conversations = state.sorted(showingArchive);
    showItems(byId("conversations"), conversations.map(conversation => {
        const { id, lastMessage, theme } = conversation;
        const title = titleOf(conversation);
        const photo = photoOf(conversation);
        const isOpen = id === openId;
        const unread = state.unread(id);
        const online = conversation.type === "PRIVATE" && Boolean(otherPerson(conversation)?.online);
        const preview = typingText(conversation, now) || previewOf(conversation);
        const at = lastMessage ? listTime(lastMessage.sentAt) : "";
        return {
            key: String(id),
            look: JSON.stringify([title, photo, isOpen && theme, isOpen, unread, online, preview, at]),
            draw: () => element("li", {},
                element("a", { class: `conversation-link${unread ? " has-unread" : ""}`, href: `#chat-${id}`, "aria-current": isOpen && "true", "data-theme": isOpen && theme },
                    face(faceId(conversation), title, { group: conversation.type === "GROUP", online, photo }),
                    element("span", { class: "conversation-name", dir: "auto" }, title, online && hidden(", online")),
                    element("span", { class: "conversation-time" }, at),
                    element("span", { class: "conversation-preview", dir: "auto" }, preview),
                    unread > 0 && element("span", { class: "unread-count" }, unread > 99 ? "99+" : String(unread), hidden(" unread")))),
        };
    }));

    byId("archive-close").hidden = !showingArchive;
    const archivedUnread = state.unreadTotal(true);
    showItems(byId("archive-row"), archivedCount > 0 && !showingArchive ? [{
        key: "archive", look: String(archivedUnread),
        draw: () => element("button", { type: "button", class: "archive-button", onclick: () => showArchive(true) }, icon("archive"), "Archived",
            archivedUnread > 0 && element("span", { class: "unread-count" }, archivedUnread > 99 ? "99+" : String(archivedUnread), hidden(" unread"))),
    }] : []);
    setText(byId("list-note"), listProblem || listNews || (!listLoaded ? "Loading your chats…"
        : conversations.length === 0 && archivedCount === 0 ? "You have no chats yet. Start one with someone whose username you know." : ""));
    byId("nothing-open").firstElementChild.textContent = !listLoaded ? ""
        : conversations.length || archivedCount ? "Choose a chat to read it here." : "Your messages will appear here.";
    const total = state.unreadTotal();
    document.title = `${total ? `(${total}) ` : ""}${openId === null ? "Chats" : titleOf(state.get(openId))} | ChatPal`;
}

function showArchive(show) {
    showingArchive = show;
    draw();
    (show ? byId("archive-close") : byId("archive-row").querySelector("button"))?.focus();
}

byId("archive-close").addEventListener("click", () => showArchive(false));

function previewOf({ type, lastMessage }) {
    if (!lastMessage) {
        return "No messages yet";
    }
    const { senderId, senderName, content, deleted, hidden: hiddenForMe } = lastMessage;
    if (deleted || hiddenForMe) {
        return "Message deleted";
    }
    return senderId === myId ? `You: ${content}` : type === "GROUP" ? `${people.nameOf(senderId, senderName)}: ${content}` : content;
}

function drawConversation() {
    const conversation = state.get(openId);
    app.classList.toggle("reading", Boolean(conversation));
    byId("nothing-open").hidden = Boolean(conversation);
    byId("open-conversation").hidden = !conversation;
    // Without a theme of its own, a chat takes the colours of the app.
    if (conversation?.theme) {
        byId("conversation").dataset.theme = conversation.theme;
    } else {
        delete byId("conversation").dataset.theme;
    }
    if (!conversation) {
        return;
    }
    const isGroup = conversation.type === "GROUP";
    const online = !isGroup && Boolean(otherPerson(conversation)?.online);
    const title = titleOf(conversation);
    const photo = photoOf(conversation);
    showItems(byId("conversation-avatar"), [{
        key: "face", look: JSON.stringify([openId, title, photo, online]),
        draw: () => face(faceId(conversation), title, { group: isGroup, online, photo }),
    }]);
    setText(byId("title-button"), title);
    setText(byId("conversation-status"), typingText(conversation, Date.now()) || statusOf(conversation));
    byId("group-button").hidden = !isGroup;
    const blocked = !isGroup && people.isBlocked(otherPerson(conversation)?.userId);
    byId("composer").hidden = blocked;
    byId("blocked-note").hidden = !blocked;
    setText(byId("blocked-note-text"), `You blocked ${title}.`);
    drawThread();
    if (atBottom) {
        scroller.scrollTop = scroller.scrollHeight;
        markRead();
    }
    drawJump();
    drawSend();
}

function drawThread() {
    const conversation = state.get(openId);
    const thread = state.thread(openId);
    const isGroup = conversation.type === "GROUP";
    const rows = threadRows(thread?.messages ?? [], { myId, firstUnread, pending: state.pending(openId) });
    const items = rows.map(row => {
        switch (row.kind) {
            case "day": {
                const label = dayLabel(row.sentAt);
                return { key: row.key, look: label, draw: () => element("li", { class: "day" }, label) };
            }
            case "unread":
                return { key: row.key, look: "", draw: () => element("li", { class: "unread-line" }, "New messages") };
            default: {
                const progress = !row.mine ? "" : row.pending ? (row.pending.problem ?? "waiting")
                    : state.isReadByOthers(openId, row.message.seq) ? "read" : "sent";
                const name = people.nameOf(row.senderId, row.message.senderName);
                const photo = state.member(openId, row.senderId)?.photoVersion;
                return {
                    key: row.key,
                    look: JSON.stringify([row.first, row.last, progress, name, photo, row.message.content, row.message.editedAt, row.message.deleted]),
                    draw: () => drawMessage(row, { progress, isGroup, name, photo }),
                };
            }
        }
    });
    for (const { userId, displayName, photoVersion } of thread ? state.typing(openId, Date.now()) : []) {
        items.push({
            key: `typing-${userId}`, look: String(photoVersion),
            draw: () => element("li", { class: "message first last", "aria-hidden": "true" },
                element("span", { class: "side" }, face(userId, people.nameOf(userId, displayName), { small: true, photo: photoVersion })),
                element("div", { class: "message-bubble typing-dots" }, element("i"), element("i"), element("i"))),
        });
    }
    showItems(byId("messages"), items);
    keepOneMenuReachable();

    const note = byId("messages-note");
    setText(note, threadProblem || (!thread ? "Loading messages…" : items.length > 0 ? ""
        : isGroup ? "No messages yet. Write the first one." : `Say hello to ${titleOf(conversation)}.`));
    note.classList.toggle("alone", items.length === 0);
}

/** Tab stops at one message's menu button, and the arrow keys go to the others. */
function keepOneMenuReachable(wanted = null) {
    const buttons = [...byId("messages").querySelectorAll(".message-menu")];
    const reachable = wanted ?? (buttons.includes(document.activeElement) ? document.activeElement : buttons.at(-1));
    for (const button of buttons) {
        button.tabIndex = button === reachable ? 0 : -1;
    }
}

byId("messages").addEventListener("keydown", event => {
    const step = { ArrowUp: -1, ArrowDown: 1 }[event.key];
    if (step && event.target.matches(".message-menu")) {
        event.preventDefault();
        const buttons = [...byId("messages").querySelectorAll(".message-menu")];
        const next = buttons[buttons.indexOf(event.target) + step];
        if (next) {
            keepOneMenuReachable(next);
            next.focus();
        }
    }
});

// On a touch screen, holding a message opens its menu.
let press;
function menuButtonFor({ target, pointerType }) {
    return pointerType !== "mouse" && target.closest(".message-bubble") && !target.closest("button")
        && target.closest(".message").querySelector(".message-menu");
}

byId("messages").addEventListener("contextmenu", event => {
    // Android reports the holding itself, and may end the touch before our own time is up.
    const button = event.pointerType && menuButtonFor(event);
    if (button) {
        event.preventDefault();
        clearTimeout(press);
        if (button.getAttribute("aria-expanded") !== "true") {
            button.click();
        }
    }
});
byId("messages").addEventListener("pointerdown", event => {
    const button = menuButtonFor(event);
    clearTimeout(press);
    if (button) {
        press = setTimeout(() => button.click(), LONG_PRESS);
    }
});
for (const end of ["pointerup", "pointercancel", "pointermove"]) {
    byId("messages").addEventListener(end, event => {
        // Fingers tremble a little; scrolling ends in a pointercancel.
        if (end !== "pointermove" || Math.hypot(event.movementX, event.movementY) > 8) {
            clearTimeout(press);
        }
    });
}

const PROGRESS = { waiting: "Sending", sent: "Sent", read: "Read" };

function drawMessage({ message, senderId, mine, first, last, pending }, { progress, isGroup, name, photo }) {
    const failed = Boolean(pending?.problem);
    const bubble = element("div", { class: "message-bubble" },
        isGroup && !mine && first ? element("p", { class: "message-sender", dir: "auto" },
            element("button", { type: "button", class: "name-button", onclick: () => profiles.openPerson(senderId) }, name))
            : !mine && hidden(`${name}: `),
        element("span", { class: "message-text", dir: "auto" }, message.deleted ? "This message was deleted" : message.content),
        element("span", { class: "message-meta" }, message.editedAt && element("span", { class: "edited" }, "edited "), clockTime(message.sentAt),
            mine && !message.deleted && icon(failed ? "problem" : progress), mine && !message.deleted && !failed && hidden(PROGRESS[progress])));
    const menu = !pending && element("button", { type: "button", class: "icon-button message-menu", "aria-label": "Message options",
        "aria-haspopup": "menu", "aria-expanded": "false", onclick: event => tools.openMessageMenu(event.currentTarget, message) }, icon("more"));
    const classes = ["message", mine && "mine", first && "first", last && "last", failed && "failed", message.deleted && "is-deleted"].filter(Boolean).join(" ");
    return element("li", { class: classes },
        !mine && element("span", { class: "side" }, last && face(senderId, name, { small: true, photo })),
        mine && menu,
        bubble,
        !mine && menu,
        failed && element("p", { class: "message-problem" }, `${pending.problem} `,
            element("button", { type: "button", class: "link-button", onclick: () => sendAgain(pending) }, "Send again"),
            element("button", { type: "button", class: "link-button", onclick: () => discard(pending) }, "Delete")));
}

function sendAgain({ clientId, content }) {
    if (live.connected) {
        state.removePending(openId, clientId);
        atBottom = true;
        sendMessage(content);
        focusOnConversation();
    }
}

function discard({ clientId }) {
    state.removePending(openId, clientId);
    draw();
    focusOnConversation();
}

function drawJump() {
    const jump = byId("jump");
    const unread = openId === null ? 0 : state.unread(openId);
    jump.hidden = atBottom || openId === null;
    jump.replaceChildren(icon("down"), unread ? plural(unread, "new message", "new messages") : "Newest messages");
}

function drawSend() {
    byId("send").disabled = !draft.value.trim() || (!editing && !live.connected);
}

function showConnection(text) {
    const bar = byId("connection");
    bar.hidden = !text;
    bar.textContent = text;
    drawSend();
}

/** For actions that have no place of their own to show what went wrong. */
function showProblem(text) {
    const bar = byId("problem");
    bar.textContent = text;
    bar.hidden = false;
    clearTimeout(problemTimer);
    problemTimer = setTimeout(() => {
        bar.hidden = true;
    }, PROBLEM_LASTS);
}

function announce(text) {
    byId("announcer").textContent = text;
}

function statusOf(conversation) {
    if (conversation.type === "GROUP") {
        const online = conversation.members.filter(({ userId, online }) => userId === myId || online).length;
        return `${plural(conversation.members.length, "member", "members")}, ${online} online`;
    }
    const other = otherPerson(conversation);
    return other?.online ? "Online" : lastSeen(other?.lastSeenAt);
}

function typingText(conversation, now) {
    const typing = state.typing(conversation.id, now);
    if (typing.length === 0) {
        return "";
    }
    return conversation.type === "PRIVATE" ? "Typing…"
        : typing.length === 1 ? `${people.nameOf(typing[0].userId, typing[0].displayName)} is typing…` : `${typing.length} people are typing…`;
}

/** A private chat is called what I call the other person. */
function titleOf(conversation) {
    const other = conversation.type === "PRIVATE" && otherPerson(conversation);
    return other ? people.nameOf(other.userId, other.displayName) : conversation.title;
}

function photoOf(conversation) {
    return conversation.type === "PRIVATE" ? otherPerson(conversation)?.photoVersion : 0;
}

function showMe({ displayName, photoVersion }) {
    byId("me-face").replaceChildren(face(myId, displayName, { small: true, photo: photoVersion }));
    setText(byId("me-name"), displayName);
}

function otherPerson(conversation) {
    return conversation.members.find(({ userId }) => userId !== myId);
}

/** A private chat looks like the other person everywhere they appear. */
function faceId(conversation) {
    return conversation.type === "PRIVATE" ? otherPerson(conversation)?.userId ?? conversation.id : conversation.id;
}

byId("group-button").addEventListener("click", () => panels.openGroup(openId));
byId("chat-menu").addEventListener("click", event => tools.openChatMenu(event.currentTarget, state.get(openId)));
byId("title-button").addEventListener("click", () => {
    const conversation = state.get(openId);
    if (conversation.type === "GROUP") {
        panels.openGroup(openId);
    } else {
        profiles.openPerson(otherPerson(conversation).userId);
    }
});
byId("unblock").addEventListener("click", async () => {
    const other = otherPerson(state.get(openId));
    try {
        await profiles.unblock(other.userId);
        focusOnConversation();
    } catch (problem) {
        announce(problem.message);
        setText(byId("blocked-note-text"), problem.message);
    }
});
byId("me").addEventListener("click", profiles.openMe);
showMe({ displayName: byId("me-name").textContent, photoVersion: Number(app.dataset.photo) });
fitDraft();
