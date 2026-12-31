// The chat page: draws the list and the open conversation, and keeps both up to date.

import { createApi } from "./api.js";
import { element, face, hidden, icon, showItems } from "./dom.js";
import { clockTime, dayLabel, lastSeen, listTime, plural } from "./format.js";
import { connectLive } from "./live.js";
import { createPanels } from "./panels.js";
import { threadRows } from "./rows.js";
import { ChatState } from "./state.js";

const PAGE = 30;
const MAX_PAGE = 100;
const MAX_LENGTH = 2000;
const TYPING_EVERY = 2000;
const NO_ANSWER_AFTER = 15_000;

const byId = id => document.getElementById(id);
const app = byId("chat-app");
const myId = Number(app.dataset.userId);
const api = createApi(app.dataset.csrf);
const state = new ChatState(myId);
const draft = byId("draft");
const scroller = byId("messages-scroll");

let openId = null;
let firstUnread = null;
let listLoaded = false;
let listProblem = "";
let listNews = "";
let threadProblem = "";
let atBottom = true;
let cameFromList = false;
let lastTypingSent = 0;
let typingTimer;
let loadingOlder = false;
const catchingUp = new Set();
const drafts = new Map();

const panels = createPanels({
    api, state, myId,
    onOpen(conversation) {
        state.putConversation(conversation);
        location.hash = `chat-${conversation.id}`;
        draw();
    },
    onChanged(conversation) {
        state.putConversation(conversation);
        draw();
    },
    onLeft: removeConversation,
});

const live = connectLive({
    async onUp() {
        showConnection("");
        await refreshEverything();
    },
    onDown: () => showConnection(listLoaded ? "Connection lost. Trying to reconnect…" : "Connecting…"),
    onEvent: handle,
    // Finds out whether the login has run out. If so, this leads to the login page.
    beforeRetry: () => api.conversations().catch(() => {}),
});

// ---- Loading ----

async function refreshEverything() {
    try {
        state.setConversations(await api.conversations());
        listLoaded = true;
        listProblem = "";
        state.closeThreadsExcept(openId);
        if (openId !== null && state.thread(openId)) {
            await catchUp(openId);
            state.settleArrived(openId);
        }
    } catch (problem) {
        listProblem = problem.message;
    }
    followAddress();
    draw();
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
    keepDraft();
    cameFromList = openId === null && listLoaded && cameFromList;
    openId = id;
    listNews = "";
    threadProblem = "";
    const unread = state.unread(id);
    firstUnread = unread > 0 ? state.get(id).lastSeq - unread + 1 : null;
    // With unread messages, start at the first of them. They only count as read once the end is reached.
    atBottom = unread === 0;
    draft.value = drafts.get(id) ?? "";
    fitDraft();
    byId("messages").replaceChildren();
    draw();
    // On a touch screen, focusing the message box would bring up the keyboard over the messages.
    (matchMedia("(pointer: fine)").matches ? draft : byId("conversation-title")).focus();

    if (!state.thread(id)) {
        const limit = Math.min(MAX_PAGE, Math.max(PAGE, unread + 10));
        try {
            const messages = await api.messages(id, { limit });
            if (!state.thread(id) && state.get(id)) {
                state.openThread(id, messages, limit);
            }
        } catch (problem) {
            if (id === openId) {
                threadProblem = problem.message;
            }
        }
        if (id !== openId) {
            return;
        }
        draw();
    }
    await catchUp(id);
    if (id === openId && !atBottom) {
        const line = scroller.querySelector(".unread-line");
        scroller.scrollTop = line ? line.offsetTop - scroller.offsetTop - 16 : scroller.scrollHeight;
        noticeScroll();
    }
}

function close() {
    keepDraft();
    const left = openId;
    openId = null;
    draw();
    byId("conversations").querySelector(`[href="#chat-${left}"]`)?.focus();
}

function removeConversation(id) {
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
    switch (type) {
        case "MESSAGE":
            receive(data);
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
        case "CONVERSATION":
            state.putConversation(data);
            break;
        case "CONVERSATION_REMOVED": {
            const title = state.get(data.conversationId)?.title;
            if (data.conversationId === openId && title) {
                listNews = `You are no longer in ${title}.`;
            }
            removeConversation(data.conversationId);
            break;
        }
        case "ERROR":
            state.failPending(data.clientId, `Not sent. ${data.detail}`);
            break;
    }
    draw();
}

function receive(event) {
    const { message } = event;
    const id = message.conversationId;
    const result = state.applyMessage(event);
    if (result === "unknown") {
        // Someone just started a private chat with us.
        refreshEverything();
    } else if (result === "gap") {
        catchUp(id).then(markRead);
    }
    if (id === openId && message.senderId !== myId) {
        if (!atBottom || document.hidden) {
            firstUnread ??= message.seq;
        }
        announce(`${message.senderName}: ${message.content}`);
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

function sendMessage(content) {
    const id = openId;
    // crypto.randomUUID only exists on secure pages, which a phone on the local network does not get.
    const clientId = Array.from(crypto.getRandomValues(new Uint8Array(12)), byte => byte.toString(16).padStart(2, "0")).join("");
    state.addPending(id, clientId, content);
    live.send("message.send", { conversationId: id, content, clientId });
    setTimeout(() => {
        if (state.pending(id).some(waiting => waiting.clientId === clientId && !waiting.problem)) {
            state.failPending(clientId, "ChatPal didn't confirm this message, so it may not have been sent.");
            draw();
        }
    }, NO_ANSWER_AFTER);
    draw();
}

draft.addEventListener("keydown", event => {
    // On a touch keyboard, Enter starts a new line and the button sends.
    if (event.key === "Enter" && !event.shiftKey && !event.isComposing && matchMedia("(pointer: fine)").matches) {
        event.preventDefault();
        byId("composer").requestSubmit();
    }
});

draft.addEventListener("input", () => {
    fitDraft();
    if (draft.value.trim() && Date.now() - lastTypingSent > TYPING_EVERY) {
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
    if (openId !== null) {
        drafts.set(openId, draft.value);
    }
}

// ---- Scrolling ----

scroller.addEventListener("scroll", noticeScroll, { passive: true });

function noticeScroll() {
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
    draft.focus();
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
    const conversations = state.sorted();
    showItems(byId("conversations"), conversations.map(conversation => {
        const { id, title, lastMessage } = conversation;
        const isOpen = id === openId;
        const unread = state.unread(id);
        const online = conversation.type === "PRIVATE" && Boolean(otherPerson(conversation)?.online);
        const preview = typingText(conversation, now) || previewOf(conversation);
        const at = lastMessage ? listTime(lastMessage.sentAt) : "";
        return {
            key: String(id),
            look: JSON.stringify([title, isOpen, unread, online, preview, at]),
            draw: () => element("li", {},
                element("a", { class: `conversation-link${unread ? " has-unread" : ""}`, href: `#chat-${id}`, "aria-current": isOpen && "true" },
                    face(faceId(conversation), title, { group: conversation.type === "GROUP", online }),
                    element("span", { class: "conversation-name", dir: "auto" }, title, online && hidden(", online")),
                    element("span", { class: "conversation-time" }, at),
                    element("span", { class: "conversation-preview", dir: "auto" }, preview),
                    unread > 0 && element("span", { class: "unread-count" }, unread > 99 ? "99+" : String(unread), hidden(" unread")))),
        };
    }));

    const note = byId("list-note");
    const text = listProblem || listNews || (!listLoaded ? "Loading your chats…"
        : conversations.length === 0 ? "You have no chats yet. Start one with someone whose username you know." : "");
    if (note.textContent !== text) {
        note.textContent = text;
    }
    byId("nothing-open").firstElementChild.textContent = !listLoaded ? ""
        : conversations.length ? "Choose a chat to read it here." : "Your messages will appear here.";
    const total = state.unreadTotal();
    document.title = `${total ? `(${total}) ` : ""}${state.get(openId)?.title ?? "Chats"} | ChatPal`;
}

function previewOf({ type, lastMessage }) {
    if (!lastMessage) {
        return "No messages yet";
    }
    const { senderId, senderName, content } = lastMessage;
    return senderId === myId ? `You: ${content}` : type === "GROUP" ? `${senderName}: ${content}` : content;
}

function drawConversation() {
    const conversation = state.get(openId);
    app.classList.toggle("reading", Boolean(conversation));
    byId("nothing-open").hidden = Boolean(conversation);
    byId("open-conversation").hidden = !conversation;
    if (!conversation) {
        return;
    }
    const isGroup = conversation.type === "GROUP";
    const online = !isGroup && Boolean(otherPerson(conversation)?.online);
    byId("conversation-avatar").replaceChildren(face(faceId(conversation), conversation.title, { group: isGroup, online }));
    byId("conversation-title").textContent = conversation.title;
    byId("conversation-status").textContent = typingText(conversation, Date.now()) || statusOf(conversation);
    byId("group-button").hidden = !isGroup;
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
    const rows = thread ? threadRows(thread.messages, { myId, firstUnread, pending: state.pending(openId) }) : [];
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
                return {
                    key: row.key,
                    look: JSON.stringify([row.first, row.last, progress, row.message.senderName]),
                    draw: () => drawMessage(row, progress, isGroup),
                };
            }
        }
    });
    for (const { userId, displayName } of thread ? state.typing(openId, Date.now()) : []) {
        items.push({
            key: `typing-${userId}`, look: "",
            draw: () => element("li", { class: "message first last", "aria-hidden": "true" },
                element("span", { class: "side" }, face(userId, displayName, { small: true })),
                element("div", { class: "message-bubble typing-dots" }, element("i"), element("i"), element("i"))),
        });
    }
    showItems(byId("messages"), items);

    const note = byId("messages-note");
    note.textContent = threadProblem || (!thread ? "Loading messages…" : items.length > 0 ? ""
        : isGroup ? "No messages yet. Write the first one." : `Say hello to ${conversation.title}.`);
    note.classList.toggle("alone", items.length === 0);
}

const PROGRESS = { waiting: "Sending", sent: "Sent", read: "Read" };

function drawMessage({ message, senderId, mine, first, last, pending }, progress, isGroup) {
    const failed = Boolean(pending?.problem);
    const bubble = element("div", { class: "message-bubble" },
        isGroup && !mine && first ? element("p", { class: "message-sender", dir: "auto" }, message.senderName)
            : !mine && hidden(`${message.senderName}: `),
        element("span", { class: "message-text", dir: "auto" }, message.content),
        element("span", { class: "message-meta" }, clockTime(message.sentAt),
            mine && icon(failed ? "problem" : progress), mine && !failed && hidden(PROGRESS[progress])));
    const classes = ["message", mine && "mine", first && "first", last && "last", failed && "failed"].filter(Boolean).join(" ");
    return element("li", { class: classes },
        !mine && element("span", { class: "side" }, last && face(senderId, message.senderName, { small: true })),
        bubble,
        failed && element("p", { class: "message-problem" }, `${pending.problem} `,
            element("button", { type: "button", class: "link-button", onclick: () => sendAgain(pending) }, "Send again"),
            element("button", { type: "button", class: "link-button", onclick: () => discard(pending) }, "Delete")));
}

function sendAgain({ clientId, content }) {
    if (live.connected) {
        state.removePending(openId, clientId);
        atBottom = true;
        sendMessage(content);
        draft.focus();
    }
}

function discard({ clientId }) {
    state.removePending(openId, clientId);
    draw();
    draft.focus();
}

function drawJump() {
    const jump = byId("jump");
    const unread = openId === null ? 0 : state.unread(openId);
    jump.hidden = atBottom || openId === null;
    jump.replaceChildren(icon("down"), unread ? plural(unread, "new message", "new messages") : "Newest messages");
}

function drawSend() {
    byId("send").disabled = !draft.value.trim() || !live.connected;
}

function showConnection(text) {
    const bar = byId("connection");
    bar.hidden = !text;
    bar.textContent = text;
    drawSend();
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
    const people = state.typing(conversation.id, now);
    if (people.length === 0) {
        return "";
    }
    return conversation.type === "PRIVATE" ? "Typing…"
        : people.length === 1 ? `${people[0].displayName} is typing…` : `${people.length} people are typing…`;
}

function otherPerson(conversation) {
    return conversation.members.find(({ userId }) => userId !== myId);
}

/** A private chat looks like the other person everywhere they appear. */
function faceId(conversation) {
    return conversation.type === "PRIVATE" ? otherPerson(conversation)?.userId ?? conversation.id : conversation.id;
}

byId("group-button").addEventListener("click", () => panels.openGroup(openId));
fitDraft();
