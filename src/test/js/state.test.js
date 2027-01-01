import assert from "node:assert/strict";
import { beforeEach, test } from "node:test";
import { ChatState } from "../../main/resources/static/js/chat/state.js";

const ASHA = 1;
const RAVI = 2;
const MEERA = 3;
const TRIP = 10;

let state;

beforeEach(() => {
    state = new ChatState(ASHA);
    state.setConversations([group()]);
});

test("a message for an open thread is added and counts as unread", () => {
    state.openThread(TRIP, [], 30);

    assert.equal(state.applyMessage(from(RAVI, 1)), "added");

    assert.deepEqual(seqs(), [1]);
    assert.equal(state.unread(TRIP), 1);
    assert.equal(state.get(TRIP).lastMessage.seq, 1);
});

test("my own messages, sent from anywhere, are not unread", () => {
    state.applyMessage(from(RAVI, 1));
    state.applyMessage(from(ASHA, 2));

    assert.equal(state.unread(TRIP), 0);
});

test("a repeated message is shown once", () => {
    state.openThread(TRIP, [message(RAVI, 1)], 30);

    state.applyMessage(from(RAVI, 1));
    state.addNewer(TRIP, [message(RAVI, 1), message(RAVI, 2)]);

    assert.deepEqual(seqs(), [1, 2]);
});

test("a message that skips a number asks for the missing ones instead of leaving a hole", () => {
    state.openThread(TRIP, [message(RAVI, 1)], 30);

    assert.equal(state.applyMessage(from(RAVI, 3)), "gap");
    assert.deepEqual(seqs(), [1]);

    state.addNewer(TRIP, [message(RAVI, 2), message(RAVI, 3)]);
    assert.deepEqual(seqs(), [1, 2, 3]);
});

test("an older message arriving late does not replace the newest one in the list", () => {
    state.applyMessage(from(RAVI, 2));
    state.applyMessage(from(RAVI, 1));

    assert.equal(state.get(TRIP).lastMessage.seq, 2);
    assert.equal(state.unread(TRIP), 2);
});

test("a message for an unknown conversation is reported", () => {
    assert.equal(state.applyMessage({ message: { ...message(RAVI, 1), conversationId: 99 } }), "unknown");
});

test("older messages go in front, until the first one is reached", () => {
    state.openThread(TRIP, [message(RAVI, 3), message(RAVI, 4)], 2);
    assert.equal(state.thread(TRIP).atStart, false);

    state.addOlder(TRIP, [message(RAVI, 1), message(RAVI, 2)]);

    assert.deepEqual(seqs(), [1, 2, 3, 4]);
    assert.equal(state.thread(TRIP).atStart, true);
});

test("read positions only move forward", () => {
    state.applyMessage(from(RAVI, 1));
    state.applyMessage(from(RAVI, 2));

    state.applyRead({ conversationId: TRIP, userId: ASHA, lastReadSeq: 2 });
    state.applyRead({ conversationId: TRIP, userId: ASHA, lastReadSeq: 1 });

    assert.equal(state.unread(TRIP), 0);
});

test("a message counts as read once every other member has read it", () => {
    state.applyMessage(from(ASHA, 1));
    assert.equal(state.isReadByOthers(TRIP, 1), false);

    state.applyRead({ conversationId: TRIP, userId: RAVI, lastReadSeq: 1 });
    assert.equal(state.isReadByOthers(TRIP, 1), false);

    // Replying shows that Meera has read it too.
    state.applyMessage(from(MEERA, 2));
    assert.equal(state.isReadByOthers(TRIP, 1), true);
});

test("a message in a group with nobody else in it is not marked as read", () => {
    state.setConversations([{ ...group(), members: [member(ASHA)] }]);

    assert.equal(state.isReadByOthers(TRIP, 1), false);
});

test("the latest activity comes first in the list", () => {
    state.setConversations([
        { ...group(), id: 1, createdAt: "2026-01-01T10:00:00Z" },
        { ...group(), id: 2, createdAt: "2026-01-03T10:00:00Z" },
        { ...group(), id: 3, createdAt: "2026-01-02T10:00:00Z" },
    ]);
    state.applyMessage({ message: { ...message(RAVI, 1), conversationId: 1, sentAt: "2026-01-04T10:00:00Z" } });

    assert.deepEqual(state.sorted().map(conversation => conversation.id), [1, 2, 3]);
});

test("someone's status changes in every conversation they are in", () => {
    state.setConversations([group(), { ...group(), id: 11 }]);

    state.applyPresence({ userId: RAVI, online: true, lastSeenAt: null });

    for (const id of [TRIP, 11]) {
        assert.equal(state.member(id, RAVI).online, true);
        assert.equal(state.member(id, MEERA).online, false);
    }
});

test("typing is forgotten after three seconds, or as soon as the message arrives", () => {
    state.applyTyping({ conversationId: TRIP, userId: RAVI }, 1000);
    state.applyTyping({ conversationId: TRIP, userId: MEERA }, 2500);

    assert.deepEqual(typing(3900), [RAVI, MEERA]);
    assert.deepEqual(typing(4000), [MEERA]);
    state.applyMessage(from(MEERA, 1));
    assert.deepEqual(typing(4000), []);
});

test("typing in a chat that is not in the list yet also ends with its message", () => {
    const first = { ...message(RAVI, 1), conversationId: 99 };
    state.applyTyping({ conversationId: 99, userId: RAVI }, 1000);

    state.applyMessage({ message: first });
    state.putConversation({ ...group(), id: 99 });

    assert.deepEqual(state.typing(99, 1500), []);
});

test("somebody typing in any conversation is noticed until they stop", () => {
    state.applyTyping({ conversationId: TRIP, userId: RAVI }, 1000);

    assert.equal(state.someoneIsTyping(3900), true);
    assert.equal(state.someoneIsTyping(4000), false);
});

test("a sent message replaces the one waiting for it", () => {
    state.openThread(TRIP, [], 30);
    state.addPending(TRIP, "a1", "Hello");
    assert.equal(state.pending(TRIP).length, 1);

    state.applyMessage({ ...from(ASHA, 1), clientId: "a1" });

    assert.equal(state.pending(TRIP).length, 0);
});

test("a refused message stays visible with the reason", () => {
    state.addPending(TRIP, "a1", "Hello");

    state.failPending("a1", "Not in this chat");

    assert.deepEqual(state.pending(TRIP).map(({ content, problem }) => [content, problem]), [["Hello", "Not in this chat"]]);
});

test("after a lost connection, a message that did arrive is not offered for sending again", () => {
    state.openThread(TRIP, [message(ASHA, 1, "Hello")], 30);
    state.addPending(TRIP, "a1", "Hello");
    state.addPending(TRIP, "a2", "Hello");

    // One of the two got through. The message sent before them must not be mistaken for the other.
    state.addNewer(TRIP, [message(ASHA, 2, "Hello")]);
    state.settleArrived(TRIP);

    assert.deepEqual(state.pending(TRIP).map(waiting => waiting.clientId), ["a2"]);
});

test("reloading the list drops conversations that are gone", () => {
    state.openThread(TRIP, [message(RAVI, 1)], 30);

    state.setConversations([]);

    assert.equal(state.get(TRIP), undefined);
    assert.equal(state.thread(TRIP), undefined);
});

test("a list that was loaded before the latest events does not undo them", () => {
    state.applyMessage(from(RAVI, 1));
    state.applyRead({ conversationId: TRIP, userId: ASHA, lastReadSeq: 1 });

    state.setConversations([group()]);
    state.putConversation({ ...group(), title: "Goa" });

    assert.equal(state.get(TRIP).title, "Goa");
    assert.equal(state.get(TRIP).lastMessage.seq, 1);
    assert.equal(state.unread(TRIP), 0);
});

test("a private chat the other person started stays, though the list leaves it out until someone writes", () => {
    state.putConversation({ ...group(), id: 11, type: "PRIVATE" });
    state.addPending(11, "a1", "Hello");

    state.setConversations([group()]);

    assert.equal(state.get(11).type, "PRIVATE");
    assert.equal(state.pending(11).length, 1);
});

test("what happened while the list was loading is not undone by it", () => {
    const events = [
        { type: "CONVERSATION", data: { ...group(), id: 11 } },
        { type: "MESSAGE", data: { message: { ...message(RAVI, 1), conversationId: 11 }, clientId: null } },
        { type: "PRESENCE", data: { userId: RAVI, online: true, lastSeenAt: null } },
        { type: "CONVERSATION_REMOVED", data: { conversationId: 12 } },
    ];

    state.setConversations([group(), { ...group(), id: 12 }], events);

    assert.equal(state.get(11).lastMessage.seq, 1);
    assert.equal(state.member(TRIP, RAVI).online, true);
    assert.equal(state.get(12), undefined);
});

test("a message sent before its chat was loaded again is recognised when it arrived", () => {
    state.setConversations([{ ...group(), lastSeq: 1 }]);
    state.addPending(TRIP, "a1", "Hello");

    state.openThread(TRIP, [message(ASHA, 1, "Hello")], 30);
    state.settleArrived(TRIP);
    assert.equal(state.pending(TRIP).length, 1);

    state.addNewer(TRIP, [message(ASHA, 2, "Hello")]);
    state.settleArrived(TRIP);
    assert.equal(state.pending(TRIP).length, 0);
});

test("the first unread message is the one after the last I read", () => {
    assert.equal(state.firstUnread(TRIP), null);
    state.applyMessage(from(ASHA, 1));
    state.applyMessage(from(RAVI, 2));
    state.applyMessage(from(RAVI, 3));

    assert.equal(state.firstUnread(TRIP), 2);
});

test("read positions the server never heard about are found", () => {
    state.applyMessage(from(RAVI, 1));
    state.applyRead({ conversationId: TRIP, userId: ASHA, lastReadSeq: 1 });

    assert.deepEqual(state.unsavedReads([group(), { ...group(), id: 11 }]), [{ conversationId: TRIP, seq: 1 }]);
});

function group() {
    return {
        id: TRIP, type: "GROUP", title: "Trip", lastSeq: 0, lastMessage: null, createdAt: "2026-01-01T10:00:00Z",
        members: [member(ASHA), member(RAVI), member(MEERA)],
    };
}

function member(userId) {
    return { userId, username: `user${userId}`, displayName: `User ${userId}`, role: "MEMBER", lastReadSeq: 0, online: false, lastSeenAt: null };
}

function message(senderId, seq, content = `message ${seq}`) {
    return { id: seq, conversationId: TRIP, seq, senderId, senderName: `User ${senderId}`, content, sentAt: `2026-01-02T10:00:0${seq}Z` };
}

function from(senderId, seq) {
    return { message: message(senderId, seq), clientId: null };
}

function seqs() {
    return state.thread(TRIP).messages.map(({ seq }) => seq);
}

function typing(now) {
    return state.typing(TRIP, now).map(({ userId }) => userId);
}

test("a new name or photo shows in every chat and on messages that are already loaded", () => {
    state.putConversation({ ...group(), id: 11, type: "PRIVATE", title: "Ravi" });
    state.openThread(TRIP, [message(RAVI, 1)], 30);
    state.applyMessage(from(RAVI, 2));

    state.applyProfile({ userId: RAVI, displayName: "Ravi Sharma", photoVersion: 4 });

    for (const id of [TRIP, 11]) {
        assert.equal(state.member(id, RAVI).displayName, "Ravi Sharma");
        assert.equal(state.member(id, RAVI).photoVersion, 4);
    }
    assert.deepEqual(state.thread(TRIP).messages.map(({ senderName }) => senderName), ["Ravi Sharma", "Ravi Sharma"]);
    assert.equal(state.get(TRIP).lastMessage.senderName, "Ravi Sharma");
});

test("a new name that arrives while the list is loading is not lost", () => {
    state.setConversations([group()], [{ type: "PROFILE", data: { userId: RAVI, displayName: "Ravi Sharma", photoVersion: 4 } }]);

    assert.equal(state.member(TRIP, RAVI).displayName, "Ravi Sharma");
});

test("an edit or delete shows in the thread and the chat list", () => {
    state.openThread(TRIP, [message(RAVI, 1)], 30);
    state.applyMessage(from(RAVI, 2));

    state.applyChange({ ...message(RAVI, 2, "fixed"), editedAt: "2026-01-02T10:05:00Z" });
    assert.deepEqual(texts(), ["message 1", "fixed"]);
    assert.equal(state.get(TRIP).lastMessage.content, "fixed");

    state.applyChange({ ...message(RAVI, 2, ""), deleted: true });
    assert.equal(state.thread(TRIP).messages[1].deleted, true);
    assert.equal(state.get(TRIP).lastMessage.deleted, true);
    assert.equal(state.unread(TRIP), 2);
});

test("messages that were loaded before a change but arrive after it don't bring the old text back", () => {
    state.openThread(TRIP, [message(RAVI, 3)], 1);
    for (const seq of [1, 2, 3, 4]) {
        state.applyChange({ ...message(RAVI, seq, ""), deleted: true });
    }

    state.addOlder(TRIP, [message(RAVI, 1), message(RAVI, 2)]);
    state.addNewer(TRIP, [message(RAVI, 4)]);
    state.refreshThread(TRIP, [message(RAVI, 1), message(RAVI, 2), message(RAVI, 3)]);
    state.setConversations([{ ...group(), lastSeq: 4, lastMessage: message(RAVI, 4) }]);

    assert.deepEqual(texts(), ["", "", "", ""]);
    assert.equal(state.get(TRIP).lastMessage.deleted, true);
});

test("a message I deleted for myself stays hidden after a later edit", () => {
    state.openThread(TRIP, [message(RAVI, 1)], 30);
    state.applyChange({ ...message(RAVI, 1, ""), hidden: true });
    state.applyChange({ ...message(RAVI, 1, "fixed"), editedAt: "2026-01-02T10:05:00Z" });

    assert.equal(state.thread(TRIP).messages[0].hidden, true);
});

test("after a lost connection, loaded messages are replaced by how they are now", () => {
    state.openThread(TRIP, [message(RAVI, 1), message(RAVI, 2)], 30);
    state.applyMessage(from(RAVI, 3));

    state.refreshThread(TRIP, [message(RAVI, 1), { ...message(RAVI, 2, "fixed"), editedAt: "2026-01-02T10:05:00Z" }]);

    assert.deepEqual(texts(), ["message 1", "fixed", "message 3"]);
});

test("archived chats have their own list and stay out of the total", () => {
    state.setConversations([group(), { ...group(), id: 11, archived: true, lastSeq: 2 }]);

    assert.deepEqual(state.sorted().map(({ id }) => id), [TRIP]);
    assert.deepEqual(state.sorted(true).map(({ id }) => id), [11]);
    assert.equal(state.unreadTotal(), 0);
    assert.equal(state.unreadTotal(true), 2);
});

test("a private chat that was deleted on another page goes away, but a new empty one stays", () => {
    const privateChat = { ...group(), type: "PRIVATE" };
    state.setConversations([{ ...privateChat, id: 11, lastSeq: 1, lastMessage: message(RAVI, 1) }]);
    state.putConversation({ ...privateChat, id: 12 });

    state.setConversations([]);

    assert.equal(state.get(11), undefined);
    assert.equal(state.get(12).id, 12);
});

function texts() {
    return state.thread(TRIP).messages.map(({ content }) => content);
}
