// Makes a text file of a chat. The file may be passed on, so it uses people's own names, not my names for them.

const PAGE = 100;
const BESIDE_TIME = " ".repeat(7);

const day = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "long", year: "numeric" });
const time = new Intl.DateTimeFormat("en-GB", { hour: "2-digit", minute: "2-digit", hour12: false });

/** Everything I can still see of a conversation, oldest first. Null if isCancelled() became true. */
export async function loadAll(api, id, onProgress, isCancelled) {
    let all = [];
    while (true) {
        const range = all.length ? { beforeSeq: all[0].seq, limit: PAGE } : { limit: PAGE };
        const older = await api.messages(id, range);
        if (isCancelled()) {
            return null;
        }
        all = [...older, ...all];
        onProgress(all.length);
        if (older.length < PAGE) {
            return all;
        }
    }
}

export function chatAsText(conversation, messages, myId, now = new Date()) {
    const other = conversation.members.find(({ userId }) => userId !== myId);
    const lines = [
        conversation.type === "GROUP" ? `ChatPal group ${conversation.title}` : `ChatPal chat with ${other.displayName} (${other.username})`,
        `Exported on ${day.format(now)} at ${time.format(now)}`,
    ];
    let previousDay = "";
    for (const { senderName, content, sentAt, editedAt, deleted } of messages.filter(({ hidden }) => !hidden)) {
        const at = new Date(sentAt);
        if (day.format(at) !== previousDay) {
            previousDay = day.format(at);
            lines.push("", previousDay);
        }
        const text = deleted ? "This message was deleted" : `${content}${editedAt ? " (edited)" : ""}`;
        lines.push(`${time.format(at)}  ${senderName}: ${text.replaceAll("\n", `\r\n${BESIDE_TIME}`)}`);
    }
    if (!previousDay) {
        lines.push("", "No messages");
    }
    // The first character tells older programs that this is UTF-8.
    return `\uFEFF${lines.join("\r\n")}\r\n`;
}

export function fileName(title, now = new Date()) {
    const safe = title.replace(/[\\/:*?"<>|\p{Cc}]+/gu, " ").replace(/\s+/g, " ").trim().slice(0, 60);
    const date = [now.getFullYear(), now.getMonth() + 1, now.getDate()].map(part => String(part).padStart(2, "0")).join("-");
    return `ChatPal ${safe} ${date}.txt`;
}

export function saveFile(name, text) {
    const address = URL.createObjectURL(new Blob([text], { type: "text/plain;charset=utf-8" }));
    const link = document.createElement("a");
    link.href = address;
    link.download = name;
    link.click();
    setTimeout(() => URL.revokeObjectURL(address), 60_000);
}
