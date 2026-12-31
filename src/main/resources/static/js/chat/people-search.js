// A field that finds people by username as you type.

import { element, face, hidden } from "./dom.js";
import { plural } from "./format.js";

const PAUSE = 250;

/** Calls onPick(person) for the chosen person. People for whom isLeftOut(id) is true are not offered. */
export function peopleSearch(root, { api, onPick, isLeftOut = () => false }) {
    const field = root.querySelector("input");
    const note = root.querySelector("[role=status]");
    const results = root.querySelector(".people");
    let timer;
    let latest = 0;

    async function search() {
        const text = field.value.trim();
        const request = ++latest;
        if (!text) {
            show([], "");
            return;
        }
        try {
            const found = await api.findPeople(text);
            if (request === latest) {
                const offered = found.filter(person => !isLeftOut(person.id));
                show(offered, offered.length ? hidden(`${plural(offered.length, "person", "people")} found`) : found.length
                    ? "They're already added." : `No one else has a username that starts with “${text}”.`);
            }
        } catch (problem) {
            if (request === latest) {
                show([], problem.message);
            }
        }
    }

    function show(people, message) {
        note.replaceChildren(message);
        results.replaceChildren(...people.map(person => element("li", {},
            element("button", { type: "button", class: "person person-button", onclick: () => onPick(person) },
                face(person.id, person.displayName, { small: true }),
                element("span", { class: "person-names" }, element("strong", {}, person.displayName), element("span", {}, person.username))))));
    }

    field.addEventListener("input", () => {
        clearTimeout(timer);
        timer = setTimeout(search, PAUSE);
    });
    field.addEventListener("keydown", event => {
        // Enter must not send the form around the field. With a single match, it picks that person.
        if (event.key === "Enter") {
            event.preventDefault();
            if (results.children.length === 1) {
                results.querySelector("button").click();
            }
        }
    });

    return {
        clear() {
            clearTimeout(timer);
            latest++;
            field.value = "";
            show([], "");
        },
        focus: () => field.focus(),
    };
}
