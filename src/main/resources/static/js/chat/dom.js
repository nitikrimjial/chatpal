// Small helpers for building page elements. Text is always added as text, never as HTML.

import { initial } from "./format.js";

const SVG = "http://www.w3.org/2000/svg";
const TONES = 6;

/** element("p", { class: "note", onclick: … }, "Hello", otherElement) */
export function element(tag, attributes = {}, ...children) {
    const made = document.createElement(tag);
    for (const [name, value] of Object.entries(attributes)) {
        if (name.startsWith("on")) {
            made.addEventListener(name.slice(2), value);
        } else if (value === true) {
            made.setAttribute(name, "");
        } else if (value !== false && value != null) {
            made.setAttribute(name, value);
        }
    }
    made.append(...children.filter(child => child != null && child !== false));
    return made;
}

export function icon(name) {
    const svg = document.createElementNS(SVG, "svg");
    svg.setAttribute("class", "icon");
    svg.setAttribute("aria-hidden", "true");
    const use = document.createElementNS(SVG, "use");
    use.setAttribute("href", `#icon-${name}`);
    svg.append(use);
    return svg;
}

/** A coloured initial. The same person or group always gets the same colour. */
export function face(id, name, { group = false, online = false, small = false } = {}) {
    // People and groups are numbered separately, so this keeps person 4 and group 4 apart.
    const tone = (group ? id + 3 : id) % TONES;
    const classes = ["face", `tone-${tone}`, group && "is-group", small && "face-small"].filter(Boolean).join(" ");
    return element("span", { class: classes, "aria-hidden": "true" }, initial(name), online && element("span", { class: "dot" }));
}

/** Changes a text only if it is different, so screen readers do not repeat it. */
export function setText(target, text) {
    if (target.textContent !== text) {
        target.textContent = text;
    }
}

export function hidden(text) {
    return element("span", { class: "visually-hidden" }, text);
}

/**
 * Makes a list show these items, touching only what changed so focus, selection and scrolling survive.
 * Each item has a key, a look (anything that changes when it must be drawn again) and a way to draw it.
 */
export function showItems(list, items) {
    const focused = list.contains(document.activeElement) ? document.activeElement : null;
    const existing = new Map([...list.children].map(child => [child.dataset.key, child]));
    let position = list.firstElementChild;
    for (const { key, look, draw } of items) {
        let child = existing.get(key);
        existing.delete(key);
        if (!child || child.dataset.look !== look) {
            const drawn = draw();
            drawn.dataset.key = key;
            drawn.dataset.look = look;
            if (child) {
                const hadFocus = child.contains(document.activeElement);
                if (position === child) {
                    position = drawn;
                }
                child.replaceWith(drawn);
                if (hadFocus) {
                    (drawn.matches("a, button") ? drawn : drawn.querySelector("a, button"))?.focus({ preventScroll: true });
                }
            }
            child = drawn;
        }
        if (child === position) {
            position = position.nextElementSibling;
        } else {
            list.insertBefore(child, position);
        }
    }
    existing.forEach(child => child.remove());
    // Moving an element takes the focus away from it.
    if (focused?.isConnected && focused !== document.activeElement) {
        focused.focus({ preventScroll: true });
    }
}
