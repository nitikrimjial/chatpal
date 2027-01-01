// Turns messages into the rows of a thread: dates, the line above unread messages, and groups of messages.

const GROUP_PAUSE = 5 * 60 * 1000;

export function threadRows(messages, { myId, firstUnread = null, pending = [] }) {
    const rows = [];
    let previous = null;
    let unreadMarked = firstUnread === null;
    const all = [
        ...messages.filter(({ hidden }) => !hidden).map(message => ({ key: `m${message.seq}`, message, senderId: message.senderId })),
        ...pending.map(waiting => ({ key: `p${waiting.clientId}`, message: waiting, senderId: myId, pending: waiting })),
    ];
    for (const { key, message, senderId, pending: waiting = null } of all) {
        const sentAt = new Date(message.sentAt);
        const newDay = !previous || previous.sentAt.toDateString() !== sentAt.toDateString();
        if (newDay) {
            rows.push({ kind: "day", key: `d${key}`, sentAt: message.sentAt });
        }
        // The first unread message itself may be one I deleted for myself.
        const startsUnread = !waiting && !unreadMarked && message.seq >= firstUnread;
        if (startsUnread) {
            unreadMarked = true;
            rows.push({ kind: "unread", key: "unread" });
        }
        const first = newDay || startsUnread || previous.senderId !== senderId || sentAt - previous.sentAt >= GROUP_PAUSE;
        if (first && previous) {
            previous.last = true;
        }
        const row = { kind: "message", key, message, senderId, sentAt, mine: senderId === myId, first, last: false, pending: waiting };
        rows.push(row);
        previous = row;
    }
    if (previous) {
        previous.last = true;
    }
    return rows;
}
