import assert from "node:assert/strict";
import { test } from "node:test";
import { chatAsText, fileName, loadAll } from "../../main/resources/static/js/chat/export.js";

const ME = 1;
const MUM = 2;
const members = [{ userId: ME, username: "asha_k", displayName: "Asha Kumar" }, { userId: MUM, username: "sunita_k", displayName: "Sunita Kumar" }];
const chat = { id: 5, type: "PRIVATE", title: "Sunita Kumar", members };

test("a chat becomes a readable text file", () => {
    const text = chatAsText(chat, [
        message(1, ME, "1 16:32", "Hi, are you coming\non Sunday?"),
        message(2, MUM, "1 16:34", "Yes!", { editedAt: "2027-01-01T16:35:00Z" }),
        message(3, MUM, "1 16:35", "", { hidden: true }),
        message(4, ME, "2 09:05", "", { deleted: true }),
    ], ME, new Date(2027, 0, 2, 18, 20));

    assert.deepEqual(text.split("\r\n"), [
        "\uFEFFChatPal chat with Sunita Kumar (sunita_k)",
        "Exported on 2 January 2027 at 18:20",
        "",
        "1 January 2027",
        "16:32  Asha Kumar: Hi, are you coming",
        "       on Sunday?",
        "16:34  Sunita Kumar: Yes! (edited)",
        "",
        "2 January 2027",
        "09:05  Asha Kumar: This message was deleted",
        "",
    ]);
});

test("a group is exported under its name", () => {
    const text = chatAsText({ ...chat, type: "GROUP", title: "Trip" }, [], ME, new Date(2027, 0, 2, 18, 20));
    assert.match(text, /ChatPal group Trip\r\n/);
    assert.match(text, /No messages/);
});

test("file names only hold characters every system accepts", () => {
    assert.equal(fileName('A/B: "C"?', new Date(2027, 0, 2)), "ChatPal A B C 2027-01-02.txt");
});

test("all pages are loaded, oldest first, until there are no more", async () => {
    const stored = Array.from({ length: 250 }, (_, i) => ({ seq: i + 11 }));
    const api = { messages: async (id, { beforeSeq = Infinity, limit }) => stored.filter(({ seq }) => seq < beforeSeq).slice(-limit) };
    const progress = [];

    const all = await loadAll(api, 5, count => progress.push(count), () => false);

    assert.deepEqual(all, stored);
    assert.deepEqual(progress, [100, 200, 250]);
    assert.equal(await loadAll(api, 5, () => {}, () => true), null);
});

function message(seq, senderId, at, content, more = {}) {
    const [day, time] = at.split(" ");
    const [hours, minutes] = time.split(":").map(Number);
    const senderName = members.find(({ userId }) => userId === senderId).displayName;
    return { seq, senderId, senderName, content, sentAt: new Date(2027, 0, Number(day), hours, minutes).toISOString(), ...more };
}
