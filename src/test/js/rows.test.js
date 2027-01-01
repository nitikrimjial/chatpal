import assert from "node:assert/strict";
import { test } from "node:test";
import { threadRows } from "../../main/resources/static/js/chat/rows.js";

const ME = 1;

test("messages one person sends in a row form a group", () => {
    const rows = threadRows([at(2, "10:00"), at(2, "10:01"), at(3, "10:02"), at(2, "10:03")], { myId: ME });

    assert.deepEqual(rows.filter(isMessage).map(({ first, last }) => [first, last]),
        [[true, false], [false, true], [true, true], [true, true]]);
});

test("a pause of five minutes starts a new group", () => {
    const rows = threadRows([at(2, "10:00"), at(2, "10:04"), at(2, "10:09")], { myId: ME });

    assert.deepEqual(rows.filter(isMessage).map(({ first }) => first), [true, false, true]);
});

test("each day starts with its date", () => {
    const rows = threadRows([at(2, "10:00", "2026-01-01"), at(2, "10:00", "2026-01-02"), at(2, "10:01", "2026-01-02")], { myId: ME });

    assert.deepEqual(rows.map(({ kind }) => kind), ["day", "message", "day", "message", "message"]);
});

test("a line marks where the unread messages start", () => {
    const rows = threadRows([at(2, "10:00"), at(2, "10:01"), at(2, "10:02")], { myId: ME, firstUnread: 2 });

    assert.deepEqual(rows.map(({ kind }) => kind), ["day", "message", "unread", "message", "message"]);
    // The line splits the group, so the first unread message shows who sent it.
    assert.deepEqual(rows.filter(isMessage).map(({ first }) => first), [true, true, false]);
});

test("messages waiting to be sent come last and join my group", () => {
    const rows = threadRows([at(ME, "10:00")], {
        myId: ME, pending: [{ clientId: "a1", content: "Hi", sentAt: new Date("2026-01-01T10:01:00").toISOString() }],
    });

    assert.deepEqual(rows.filter(isMessage).map(({ mine, first, last }) => [mine, first, last]), [[true, true, false], [true, false, true]]);
    assert.equal(rows.at(-1).pending.clientId, "a1");
});

test("messages I deleted for myself leave no trace", () => {
    const messages = [at(2, "10:00"), { ...at(3, "10:01"), hidden: true }, { ...at(2, "10:02"), hidden: true }, at(2, "10:03")];

    const rows = threadRows(messages, { myId: ME, firstUnread: 2 });

    assert.deepEqual(rows.map(({ kind, message }) => message?.seq ?? kind), ["day", 1, "unread", 4]);
});

test("every row has its own key", () => {
    const rows = threadRows([at(2, "10:00", "2026-01-01"), at(2, "10:00", "2026-01-02")], {
        myId: ME, firstUnread: 2, pending: [{ clientId: "a1", content: "Hi", sentAt: new Date("2026-01-02T10:01:00").toISOString() }],
    });

    assert.equal(new Set(rows.map(({ key }) => key)).size, rows.length);
});

let seq = 0;

function at(senderId, time, day = "2026-01-01") {
    seq = time === "10:00" && day === "2026-01-01" ? 1 : seq + 1;
    // Local time, as the page shows it.
    return { seq, senderId, senderName: `User ${senderId}`, content: "Hi", sentAt: new Date(`${day}T${time}:00`).toISOString() };
}

function isMessage(row) {
    return row.kind === "message";
}
