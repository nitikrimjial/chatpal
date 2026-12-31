// What the page knows about conversations and messages. No page elements here, so it can be tested on its own.

const TYPING_LASTS = 3000;

export class ChatState {
    #myId;
    #conversations = new Map();
    // Threads hold an unbroken run of messages, ordered by their number.
    #threads = new Map();
    #pending = new Map();
    #typing = new Map();

    constructor(myId) {
        this.#myId = myId;
    }

    get(id) {
        return this.#conversations.get(id);
    }

    thread(id) {
        return this.#threads.get(id);
    }

    member(id, userId) {
        return this.get(id)?.members.find(member => member.userId === userId);
    }

    /** The conversations with the latest activity first. */
    sorted() {
        const activity = conversation => Date.parse(conversation.lastMessage?.sentAt ?? conversation.createdAt);
        return [...this.#conversations.values()].sort((a, b) => activity(b) - activity(a));
    }

    /** Events that arrived while the list was loading are applied to it again, because it may be older than they are. */
    setConversations(list, events = []) {
        // Empty private chats are only listed for the person who started them. Nobody can leave one, so ours stay.
        const unlisted = [...this.#conversations.values()].filter(({ type }) => type === "PRIVATE");
        this.#conversations = new Map([...unlisted, ...list.map(conversation => this.#keepNewer(conversation))]
            .map(conversation => [conversation.id, conversation]));
        events.forEach(event => this.#replay(event));
        for (const id of [...this.#threads.keys(), ...this.#pending.keys()]) {
            if (!this.#conversations.has(id)) {
                this.remove(id);
            }
        }
    }

    #replay({ type, data }) {
        switch (type) {
            case "MESSAGE":
                this.applyMessage(data);
                break;
            case "READ":
                this.applyRead(data);
                break;
            case "PRESENCE":
                this.applyPresence(data);
                break;
            case "CONVERSATION":
                this.putConversation(data);
                break;
            case "CONVERSATION_REMOVED":
                this.remove(data.conversationId);
                break;
        }
    }

    putConversation(conversation) {
        this.#conversations.set(conversation.id, this.#keepNewer(conversation));
    }

    /** A conversation can be older than what live events have told us since it was loaded. */
    #keepNewer(conversation) {
        const known = this.get(conversation.id);
        if (known?.lastSeq > conversation.lastSeq) {
            conversation.lastSeq = known.lastSeq;
            conversation.lastMessage = known.lastMessage;
        }
        for (const member of conversation.members) {
            member.lastReadSeq = Math.max(member.lastReadSeq, this.member(conversation.id, member.userId)?.lastReadSeq ?? 0);
        }
        return conversation;
    }

    remove(id) {
        for (const map of [this.#conversations, this.#threads, this.#pending, this.#typing]) {
            map.delete(id);
        }
    }

    unread(id) {
        const conversation = this.get(id);
        return conversation ? Math.max(0, conversation.lastSeq - (this.member(id, this.#myId)?.lastReadSeq ?? 0)) : 0;
    }

    /** The number of the first message I have not read, or null. */
    firstUnread(id) {
        return this.unread(id) > 0 ? this.get(id).lastSeq - this.unread(id) + 1 : null;
    }

    /** What I have read according to this page but not according to a list that was just loaded. */
    unsavedReads(list) {
        return list.map(({ id, members }) => ({
            conversationId: id,
            seq: this.member(id, this.#myId)?.lastReadSeq ?? 0,
            saved: members.find(({ userId }) => userId === this.#myId)?.lastReadSeq ?? 0,
        })).filter(({ seq, saved }) => seq > saved).map(({ conversationId, seq }) => ({ conversationId, seq }));
    }

    unreadTotal() {
        return [...this.#conversations.keys()].reduce((total, id) => total + this.unread(id), 0);
    }

    isReadByOthers(id, seq) {
        const others = this.get(id)?.members.filter(member => member.userId !== this.#myId) ?? [];
        return others.length > 0 && others.every(member => member.lastReadSeq >= seq);
    }

    openThread(id, messages, limit) {
        this.#threads.set(id, { messages, atStart: messages.length < limit || messages[0].seq === 1 });
    }

    /** Forgets loaded messages, so the thread is loaded again when it is next opened. */
    closeThreadsExcept(id) {
        for (const other of this.#threads.keys()) {
            if (other !== id) {
                this.#threads.delete(other);
            }
        }
    }

    addOlder(id, messages) {
        const thread = this.thread(id);
        const oldest = thread.messages[0]?.seq ?? Infinity;
        thread.messages = [...messages.filter(({ seq }) => seq < oldest), ...thread.messages];
        thread.atStart = messages.length === 0 || messages[0].seq === 1;
    }

    addNewer(id, messages) {
        const thread = this.thread(id);
        const newest = this.newestLoaded(id);
        thread.messages = [...thread.messages, ...messages.filter(({ seq }) => seq > newest)];
    }

    newestLoaded(id) {
        return this.thread(id)?.messages.at(-1)?.seq ?? 0;
    }

    /**
     * Takes in a message that just arrived. Answers "unknown" if its conversation is not in the list, and "gap" if
     * messages before it are missing; the caller then has to load them.
     */
    applyMessage({ message, clientId }) {
        const id = message.conversationId;
        this.#settle(id, clientId);
        this.#typing.get(id)?.delete(message.senderId);
        const conversation = this.get(id);
        if (!conversation) {
            return "unknown";
        }
        if (message.seq > conversation.lastSeq) {
            conversation.lastSeq = message.seq;
            conversation.lastMessage = message;
        }
        // Whoever writes has read everything before it.
        this.applyRead({ conversationId: id, userId: message.senderId, lastReadSeq: message.seq });

        const thread = this.thread(id);
        if (!thread || message.seq <= this.newestLoaded(id)) {
            return "known";
        }
        if (message.seq > this.newestLoaded(id) + 1) {
            return "gap";
        }
        thread.messages = [...thread.messages, message];
        return "added";
    }

    applyRead({ conversationId, userId, lastReadSeq }) {
        const member = this.member(conversationId, userId);
        if (member) {
            member.lastReadSeq = Math.max(member.lastReadSeq, lastReadSeq);
        }
    }

    applyPresence({ userId, online, lastSeenAt }) {
        for (const id of this.#conversations.keys()) {
            const member = this.member(id, userId);
            if (member) {
                member.online = online;
                member.lastSeenAt = lastSeenAt;
            }
        }
    }

    applyTyping({ conversationId, userId }, now) {
        if (!this.#typing.has(conversationId)) {
            this.#typing.set(conversationId, new Map());
        }
        this.#typing.get(conversationId).set(userId, now + TYPING_LASTS);
    }

    /** The members who are typing right now. */
    typing(id, now) {
        return [...this.#typing.get(id) ?? []]
            .filter(([, until]) => until > now)
            .map(([userId]) => this.member(id, userId))
            .filter(Boolean);
    }

    someoneIsTyping(now) {
        return [...this.#conversations.keys()].some(id => this.typing(id, now).length > 0);
    }

    /** Messages of mine that the server has not confirmed yet, or has refused. */
    pending(id) {
        return this.#pending.get(id) ?? [];
    }

    addPending(id, clientId, content) {
        const after = Math.max(this.newestLoaded(id), this.get(id)?.lastSeq ?? 0);
        const waiting = { clientId, content, sentAt: new Date().toISOString(), after, problem: null };
        this.#pending.set(id, [...this.pending(id), waiting]);
    }

    failPending(clientId, problem) {
        for (const waiting of [...this.#pending.values()].flat()) {
            if (waiting.clientId === clientId) {
                waiting.problem = problem;
            }
        }
    }

    removePending(id, clientId) {
        this.#settle(id, clientId);
    }

    /**
     * After a lost connection, confirmations may be missing. Finds waiting messages among those that were loaded
     * since, so they are not offered for sending again.
     */
    settleArrived(id) {
        const mine = (this.thread(id)?.messages ?? []).filter(({ senderId }) => senderId === this.#myId);
        const matched = new Set();
        for (const waiting of this.pending(id)) {
            const arrived = mine.find(({ seq, content }) => seq > waiting.after && content === waiting.content && !matched.has(seq));
            if (arrived) {
                matched.add(arrived.seq);
                this.#settle(id, waiting.clientId);
            }
        }
    }

    #settle(id, clientId) {
        if (clientId && this.#pending.has(id)) {
            this.#pending.set(id, this.pending(id).filter(waiting => waiting.clientId !== clientId));
        }
    }
}
