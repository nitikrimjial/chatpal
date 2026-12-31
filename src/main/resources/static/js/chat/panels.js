// The panels for starting chats and managing groups.

import { element, face, hidden, icon, showItems } from "./dom.js";
import { lastSeen } from "./format.js";
import { peopleSearch } from "./people-search.js";

const byId = id => document.getElementById(id);

export function createPanels({ api, state, myId, onOpen, onChanged, onLeft }) {
    const newChat = byId("new-chat");
    const newGroup = byId("new-group");
    const group = byId("group");
    const chosen = new Map();
    let groupId = null;

    for (const panel of document.querySelectorAll("dialog")) {
        // A click on the dark area around a panel closes it.
        panel.addEventListener("mousedown", event => {
            if (event.target === panel) {
                panel.close();
            }
        });
        // What went wrong is old news once someone starts fixing it.
        panel.addEventListener("input", () => {
            for (const problem of panel.querySelectorAll(".form-problem")) {
                problem.hidden = true;
            }
        });
    }

    /** Runs an action, showing what went wrong inside the panel. Ignores further clicks until it is done. */
    let busy = false;
    async function attempt(problemId, action) {
        if (busy) {
            return;
        }
        busy = true;
        const problem = byId(problemId);
        problem.hidden = true;
        try {
            await action();
        } catch (error) {
            problem.textContent = error.message;
            problem.hidden = false;
        } finally {
            busy = false;
        }
    }

    // New chat
    const chatSearch = peopleSearch(byId("chat-search"), {
        api,
        onPick: person => attempt("new-chat-problem", async () => {
            const conversation = await api.openPrivateChat(person.id);
            newChat.close();
            onOpen(conversation);
        }),
    });
    byId("new-chat-button").addEventListener("click", () => {
        chatSearch.clear();
        byId("new-chat-problem").hidden = true;
        newChat.showModal();
        chatSearch.focus();
    });

    // New group
    const groupSearch = peopleSearch(byId("group-search"), {
        api,
        isLeftOut: id => chosen.has(id),
        onPick: person => {
            chosen.set(person.id, person);
            groupSearch.clear();
            groupSearch.focus();
            showChosen();
        },
    });
    function showChosen() {
        byId("chosen").replaceChildren(...[...chosen.values()].map(person => element("li", {},
            element("button", {
                type: "button",
                onclick: () => {
                    chosen.delete(person.id);
                    showChosen();
                    groupSearch.focus();
                },
            }, hidden("Remove "), element("span", {}, person.displayName), icon("close")))));
    }
    byId("new-group-button").addEventListener("click", () => {
        newChat.close();
        chosen.clear();
        showChosen();
        groupSearch.clear();
        byId("group-name").value = "";
        byId("new-group-problem").hidden = true;
        newGroup.showModal();
        byId("group-name").focus();
    });
    byId("new-group-form").addEventListener("submit", event => {
        event.preventDefault();
        attempt("new-group-problem", async () => {
            const name = byId("group-name").value.trim();
            if (!name) {
                byId("group-name").focus();
                throw new Error("Give the group a name.");
            }
            if (chosen.size === 0) {
                groupSearch.focus();
                throw new Error("Add at least one person.");
            }
            const conversation = await api.createGroup(name, [...chosen.keys()]);
            newGroup.close();
            onOpen(conversation);
        });
    });

    // Members of a group
    const memberSearch = peopleSearch(byId("member-search"), {
        api,
        isLeftOut: id => Boolean(state.member(groupId, id)),
        onPick: person => attempt("group-problem", async () => {
            onChanged(await api.addMembers(groupId, [person.id]));
            memberSearch.clear();
            memberSearch.focus();
        }),
    });
    byId("rename-form").addEventListener("submit", event => {
        event.preventDefault();
        attempt("group-problem", async () => {
            const name = byId("new-name").value.trim();
            if (!name) {
                byId("new-name").focus();
                throw new Error("Give the group a name.");
            }
            onChanged(await api.rename(groupId, name));
            group.close();
        });
    });
    byId("leave-button").addEventListener("click", async () => {
        const { title } = state.get(groupId);
        if (await confirm(`Leave ${title}?`, "You won't see its messages any more. Someone in the group has to add you again.", "Leave group")) {
            attempt("group-problem", async () => {
                const left = groupId;
                await api.removeMember(left, myId);
                group.close();
                onLeft(left);
            });
        }
    });

    function openGroup(id) {
        groupId = id;
        byId("group-problem").hidden = true;
        byId("new-name").value = state.get(id).title;
        memberSearch.clear();
        byId("members").replaceChildren();
        refresh();
        group.showModal();
        byId("group-title").tabIndex = -1;
        byId("group-title").focus();
    }

    /** Keeps the open panel up to date with live changes. */
    function refresh() {
        const conversation = state.get(groupId);
        if (!conversation) {
            group.close();
            return;
        }
        const isAdmin = state.member(groupId, myId)?.role === "ADMIN";
        byId("rename-form").hidden = !isAdmin;
        byId("member-search").hidden = !isAdmin;
        showItems(byId("members"), conversation.members.map(member => {
            const isMe = member.userId === myId;
            const online = isMe || member.online;
            const status = online ? "Online" : lastSeen(member.lastSeenAt);
            const detail = member.role === "ADMIN" ? `Admin, ${status[0].toLowerCase()}${status.slice(1)}` : status;
            const removable = isAdmin && !isMe;
            return {
                key: String(member.userId),
                look: JSON.stringify([online, detail, removable]),
                draw: () => element("li", { class: "person" },
                    face(member.userId, member.displayName, { online, small: true }),
                    element("span", { class: "person-names" },
                        element("strong", {}, isMe ? `${member.displayName} (you)` : member.displayName), element("span", {}, detail)),
                    removable && element("button", { type: "button", class: "btn btn-outline-secondary", onclick: () => removeMember(member) },
                        "Remove", hidden(` ${member.displayName}`))),
            };
        }));
    }

    async function removeMember({ userId, displayName }) {
        const { title } = state.get(groupId);
        if (await confirm(`Remove ${displayName}?`, `They won't see messages in ${title} any more.`, "Remove")) {
            await attempt("group-problem", () => api.removeMember(groupId, userId));
            // The button that had the focus goes away with the person.
            byId("group-title").focus();
        }
    }

    function confirm(title, text, action) {
        const panel = byId("confirm");
        byId("confirm-title").textContent = title;
        byId("confirm-text").textContent = text;
        byId("confirm-yes").textContent = action;
        panel.returnValue = "no";
        panel.showModal();
        return new Promise(resolve => panel.addEventListener("close", () => resolve(panel.returnValue === "yes"), { once: true }));
    }

    return {
        openGroup,
        refresh: () => group.open && refresh(),
        startNewChat: () => byId("new-chat-button").click(),
    };
}
