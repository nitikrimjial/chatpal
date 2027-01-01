// A field that finds contacts by any of their names, and other people by username, as you type.

import { element, face, hidden } from "./dom.js";
import { plural } from "./format.js";

const PAUSE = 250;

/**
 * Calls onPick(person) for the chosen person. People for whom isLeftOut(id) is true are not offered. With listContacts,
 * all contacts are offered before anything is typed.
 */
export function peopleSearch(root, { api, people, listContacts = false, onPick, isLeftOut = () => false }) {
    const field = root.querySelector("input");
    const note = root.querySelector("[role=status]");
    const results = root.querySelector(".people");
    let timer;
    let latest = 0;

    function contacts() {
        const text = field.value.trim();
        return text || listContacts ? people.matching(text).filter(({ id }) => !isLeftOut(id)) : [];
    }

    async function search() {
        const text = field.value.trim();
        const request = ++latest;
        if (!text) {
            return;
        }
        try {
            const found = await api.findPeople(text);
            if (request === latest) {
                const known = contacts();
                const offered = [...known, ...found.filter(({ id }) => !isLeftOut(id) && !known.some(contact => contact.id === id))];
                show(offered, offered.length ? hidden(`${plural(offered.length, "person", "people")} found`) : found.length
                    ? "They're already added." : `No one else has a username that starts with “${text}”.`);
            }
        } catch (problem) {
            if (request === latest) {
                show(contacts(), problem.message);
            }
        }
    }

    function show(offered, message) {
        note.replaceChildren(message);
        results.replaceChildren(...offered.map(person => {
            const name = people.nameOf(person.id, person.displayName);
            const details = name === person.displayName ? person.username : `${person.displayName}, ${person.username}`;
            return element("li", {},
                element("button", { type: "button", class: "person person-button", onclick: () => onPick(person) },
                    face(person.id, name, { small: true, photo: person.photoVersion }),
                    element("span", { class: "person-names" }, element("strong", {}, name), element("span", {}, details))));
        }));
    }

    field.addEventListener("input", () => {
        clearTimeout(timer);
        latest++;
        show(contacts(), "");
        timer = setTimeout(search, PAUSE);
    });
    field.addEventListener("keydown", event => {
        // Enter must not send the form around the field. With a single match, it picks that person.
        if (event.key === "Enter") {
            event.preventDefault();
            if (field.value.trim() && results.children.length === 1) {
                results.querySelector("button").click();
            }
        }
    });

    return {
        clear() {
            clearTimeout(timer);
            latest++;
            field.value = "";
            show(contacts(), "");
        },
        focus: () => field.focus(),
    };
}
