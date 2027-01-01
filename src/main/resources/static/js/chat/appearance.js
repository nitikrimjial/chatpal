// The colours of the whole app and of single chats. The colours themselves are in themes.css.

import { createChoice } from "./choice.js";

const byId = id => document.getElementById(id);
const root = document.documentElement;

export function createAppearance({ api, state, draw, showProblem }) {
    const appPanel = byId("appearance");
    const chatPanel = byId("chat-theme");
    // One choice per chat, so that a slow save still belongs to the right one.
    const chats = new Map();
    let shownChat = null;

    /** In the panel it happened in, or on the page if that was closed. */
    function problemIn(panel, text) {
        if (!panel.open) {
            showProblem(text);
            return;
        }
        const problem = panel.querySelector(".form-problem");
        problem.textContent = text;
        problem.hidden = false;
    }

    function check(panel, name, value) {
        for (const option of panel.querySelectorAll(`[name="${name}"]`)) {
            option.checked = option.value === value;
        }
    }

    function open(panel) {
        panel.querySelector(".form-problem").hidden = true;
        panel.showModal();
        panel.querySelector(":checked").focus();
    }

    // ---- The whole app ----

    const app = createChoice({
        value: `${root.dataset.brightness} ${root.dataset.theme}`,
        show(value) {
            const [brightness, theme] = value.split(" ");
            Object.assign(root.dataset, { brightness, theme });
            check(appPanel, "brightness", brightness);
            check(appPanel, "app-theme", theme);
            colourBrowser();
        },
        save(value) {
            const [brightness, theme] = value.split(" ");
            return api.changeAppearance({ brightness, theme });
        },
        onProblem: text => problemIn(appPanel, text),
    });

    /** Phones colour the bar around the page like the page itself. */
    function colourBrowser() {
        byId("browser-colour").content = getComputedStyle(document.body).backgroundColor;
    }

    appPanel.addEventListener("change", () => {
        const { brightness, "app-theme": theme } = Object.fromEntries(new FormData(byId("appearance-form")));
        app.choose(`${brightness} ${theme}`);
    });
    matchMedia("(prefers-color-scheme: dark)").addEventListener("change", colourBrowser);
    colourBrowser();

    // ---- One chat ----

    function choiceFor(id) {
        if (!chats.has(id)) {
            chats.set(id, createChoice({
                value: state.get(id).theme ?? "",
                show(value) {
                    const conversation = state.get(id);
                    if (conversation) {
                        conversation.theme = value || null;
                        draw();
                    }
                    if (id === shownChat) {
                        check(chatPanel, "chat-theme", value);
                    }
                },
                save: value => api.changeTheme(id, value || null),
                onProblem: text => problemIn(chatPanel, text),
            }));
        }
        return chats.get(id);
    }

    chatPanel.addEventListener("change", ({ target }) => choiceFor(shownChat).choose(target.value));

    return {
        openApp(onClose) {
            appPanel.addEventListener("close", onClose, { once: true });
            check(appPanel, "brightness", root.dataset.brightness);
            check(appPanel, "app-theme", root.dataset.theme);
            open(appPanel);
        },
        openChat(conversation) {
            shownChat = conversation.id;
            check(chatPanel, "chat-theme", conversation.theme ?? "");
            open(chatPanel);
        },
        appChanged: ({ brightness, theme }) => app.changedElsewhere(`${brightness} ${theme}`),
        /** Call this when the server sent a chat. A theme that is still being saved here stays. */
        chatChanged(id) {
            if (chats.has(id) && state.get(id)) {
                chats.get(id).changedElsewhere(state.get(id).theme ?? "");
            }
        },
        chatsLoaded() {
            [...chats.keys()].forEach(id => this.chatChanged(id));
        },
    };
}
