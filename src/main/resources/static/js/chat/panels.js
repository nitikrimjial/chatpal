// The panels for starting chats and managing groups.

import { attempt, confirm } from "./dialogs.js";
import { element, face, hidden, icon, showItems } from "./dom.js";
import { lastSeen } from "./format.js";
import { peopleSearch } from "./people-search.js";

const byId = id => document.getElementById(id);

export function createPanels({ api, people, state, myId, onOpen, onChanged, onLeft, onPerson }) {
    const newChat = byId("new-chat");
    const newGroup = byId("new-group");
    const group = byId("group");
    const chosen = new Map();
    let groupId = null;

    // New chat
    const chatSearch = peopleSearch(byId("chat-search"), {
        api, people, listContacts: true,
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
        api, people, listContacts: true,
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
            }, hidden("Remove "), element("span", {}, people.nameOf(person.id, person.displayName)), icon("close")))));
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
        api, people,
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
    async function leaveGroup() {
        const { title } = state.get(groupId);
        if (await confirm(`Leave ${title}?`, "You won't see its messages any more. Someone in the group has to add you again.", "Leave group")) {
            attempt("group-problem", async () => {
                const left = groupId;
                await api.removeMember(left, myId);
                group.close();
                onLeft(left);
            });
        }
    }
    byId("leave-button").addEventListener("click", leaveGroup);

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
            const name = isMe ? `${member.displayName} (you)` : people.nameOf(member.userId, member.displayName);
            const online = isMe || member.online;
            const status = online ? "Online" : lastSeen(member.lastSeenAt);
            const detail = member.role === "ADMIN" ? `Admin, ${status[0].toLowerCase()}${status.slice(1)}` : status;
            const removable = isAdmin && !isMe;
            return {
                key: String(member.userId),
                look: JSON.stringify([name, member.photoVersion, online, detail, removable]),
                draw: () => element("li", { class: "person" },
                    face(member.userId, name, { online, small: true, photo: member.photoVersion }),
                    element("span", { class: "person-names" },
                        element("button", { type: "button", class: "name-button", onclick: () => onPerson(member.userId) }, name),
                        element("span", {}, detail)),
                    removable && element("button", { type: "button", class: "btn btn-outline-secondary", onclick: () => removeMember(member.userId, name) },
                        "Remove", hidden(` ${name}`))),
            };
        }));
    }

    async function removeMember(userId, name) {
        const { title } = state.get(groupId);
        if (await confirm(`Remove ${name}?`, `They won't see messages in ${title} any more.`, "Remove")) {
            await attempt("group-problem", () => api.removeMember(groupId, userId));
            // The button that had the focus goes away with the person.
            byId("group-title").focus();
        }
    }

    return {
        openGroup,
        /** Asks first. The group's panel is open behind the question, to show what goes wrong. */
        leave(id) {
            openGroup(id);
            leaveGroup();
        },
        refresh: () => group.open && refresh(),
    };
}
