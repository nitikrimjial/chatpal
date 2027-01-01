// What can be done with a message or a whole chat: edit, copy, delete, archive and export.

import { confirm } from "./dialogs.js";
import { chatAsText, fileName, loadAll, saveFile } from "./export.js";
import { plural } from "./format.js";
import { openMenu } from "./menu.js";

const EDITABLE_FOR = 15 * 60 * 1000;

const byId = id => document.getElementById(id);

export function createTools({ api, people, state, myId, onEdit, onTheme, onLeave, onRemoved, draw, announce, showProblem }) {
    /** Runs an action and says so if it fails. There is no open panel to show it in. */
    async function attempt(action) {
        try {
            await action();
        } catch (problem) {
            showProblem(problem.message);
        }
    }

    function openMessageMenu(anchor, message) {
        const mine = message.senderId === myId;
        const conversation = state.get(message.conversationId);
        const other = conversation.type === "PRIVATE" && conversation.members.find(({ userId }) => userId !== myId);
        const editable = mine && !message.deleted && Date.now() - Date.parse(message.sentAt) < EDITABLE_FOR
            && !(other && people.isBlocked(other.userId));
        // On touch screens the button is not shown, because the message itself is held.
        const near = matchMedia("(hover: none)").matches ? anchor.closest(".message").querySelector(".message-bubble") : anchor;
        openMenu(anchor, "Message", [
            editable && { text: "Edit", action: () => onEdit(message) },
            // Browsers only allow this on secure pages.
            !message.deleted && navigator.clipboard && { text: "Copy text", action: () => attempt(async () => {
                await navigator.clipboard.writeText(message.content);
                announce("Copied");
            }) },
            { text: "Delete for me", danger: true, action: () => deleteForMe(message) },
            mine && !message.deleted && { text: "Delete for everyone", danger: true, action: () => deleteForEveryone(message) },
        ], near);
    }

    async function deleteForMe(message) {
        if (await confirm("Delete for you?", "The message disappears on your side only. You can't undo this.", "Delete for me")) {
            attempt(async () => {
                await api.deleteMessage(message.id, "me");
                state.applyChange({ ...message, content: "", hidden: true });
                draw();
            });
        }
    }

    async function deleteForEveryone(message) {
        if (await confirm("Delete for everyone?", "The text is removed for good, and everyone sees “This message was deleted”. "
            + "Someone may already have read or copied it.", "Delete for everyone")) {
            attempt(async () => {
                await api.deleteMessage(message.id, "everyone");
                state.applyChange({ ...message, content: "", editedAt: null, deleted: true });
                draw();
            });
        }
    }

    function openChatMenu(anchor, conversation) {
        const { id, archived, type } = conversation;
        openMenu(anchor, "Chat", [
            { text: archived ? "Move out of archive" : "Archive", action: () => attempt(async () => {
                await (archived ? api.unarchive(id) : api.archive(id));
                conversation.archived = !archived;
                draw();
                announce(archived ? "Moved out of the archive" : "Archived");
            }) },
            { text: "Chat theme", action: () => onTheme(conversation) },
            { text: "Export as a text file", action: () => exportChat(conversation) },
            type === "GROUP" ? { text: "Leave group", danger: true, action: () => onLeave(id) }
                : { text: "Delete chat", danger: true, action: () => deleteChat(conversation) },
        ]);
    }

    async function deleteChat({ id, members }) {
        const other = members.find(({ userId }) => userId !== myId);
        const name = people.nameOf(other.userId, other.displayName);
        if (await confirm(`Delete your chat with ${name}?`, `All messages disappear on your side, and you can't undo this. ${name} keeps `
            + "their copy and isn't told. To keep a copy yourself, export the chat first.", "Delete chat")) {
            attempt(async () => {
                await api.clearChat(id);
                onRemoved(id);
            });
        }
    }

    async function exportChat(conversation) {
        const panel = byId("export");
        const note = byId("export-note");
        note.textContent = "Collecting messages…";
        byId("export-problem").hidden = true;
        panel.showModal();
        // Closing the panel cancels. If it is opened again meanwhile, the first export must still stop.
        let cancelled = false;
        panel.addEventListener("close", () => {
            cancelled = true;
        }, { once: true });
        try {
            const messages = await loadAll(api, conversation.id, count => {
                if (!cancelled) {
                    note.textContent = `Collecting messages… ${count}`;
                }
            }, () => cancelled);
            if (messages) {
                saveFile(fileName(conversation.title), chatAsText(conversation, messages, myId));
                panel.close();
                announce(`Exported ${plural(messages.length, "message", "messages")}`);
            }
        } catch (problem) {
            if (!cancelled) {
                note.textContent = "";
                byId("export-problem").textContent = problem.message;
                byId("export-problem").hidden = false;
            }
        }
    }

    return { openMessageMenu, openChatMenu };
}
