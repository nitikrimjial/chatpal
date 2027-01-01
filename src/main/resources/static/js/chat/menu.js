// The small menu of a message or chat. There is one, filled again each time it opens.

import { element } from "./dom.js";

const GAP = 4;
const menu = document.getElementById("menu");
let opener = null;

/** Opens next to a button, or to another element. Each item has a text and an action; empty items are left out. */
export function openMenu(anchor, label, items, near = anchor) {
    closeMenu();
    opener = anchor;
    menu.setAttribute("aria-label", label);
    menu.replaceChildren(...items.filter(Boolean).map(({ text, action, danger = false }) => element("button", {
        type: "button", role: "menuitem", tabindex: "-1", class: danger && "danger",
        onclick: () => {
            closeMenu(true);
            action();
        },
    }, text)));
    menu.showPopover();
    const at = near.getBoundingClientRect();
    const { width, height } = menu.getBoundingClientRect();
    const below = at.bottom + GAP + height <= innerHeight;
    menu.style.top = `${Math.max(GAP, below ? at.bottom + GAP : at.top - GAP - height)}px`;
    menu.style.left = `${Math.min(Math.max(GAP, at.right - width), innerWidth - width - GAP)}px`;
    menu.firstElementChild.focus();
    anchor.setAttribute("aria-expanded", "true");
}

function closeMenu(returnFocus = false) {
    if (opener) {
        menu.hidePopover();
        opener.setAttribute("aria-expanded", "false");
        if (returnFocus) {
            opener.focus();
        }
        opener = null;
    }
}

// The browser's own way of closing popovers would also close the menu when a finger that opened it is lifted.
document.addEventListener("pointerdown", ({ target }) => {
    if (!menu.contains(target) && !opener?.contains(target)) {
        closeMenu();
    }
}, true);
addEventListener("resize", () => closeMenu());
addEventListener("wheel", () => closeMenu(), { passive: true });

menu.addEventListener("keydown", event => {
    const items = [...menu.children];
    const current = items.indexOf(document.activeElement);
    const next = { ArrowDown: current + 1, ArrowUp: current - 1, Home: 0, End: items.length - 1 }[event.key];
    if (next !== undefined) {
        event.preventDefault();
        items.at(next % items.length).focus();
    } else if (event.key === "Tab" || event.key === "Escape") {
        event.preventDefault();
        closeMenu(true);
    }
});
