// The panels for my own profile, other people's profiles, blocking and reporting.

import { attempt, closeAll, confirm } from "./dialogs.js";
import { element, face, hidden, icon } from "./dom.js";
import { plural } from "./format.js";
import { createPhotoEditor } from "./photo-editor.js";

const MAX_LINKS = 5;
const MAX_ABOUT = 200;

const byId = id => document.getElementById(id);

/** onMe(profile) is called when my own name or photo changed, onPeople() when contacts or blocks did. */
export function createProfiles({ api, people, onOpen, onMe, onPeople, onAppearance, announce }) {
    const person = byId("person");
    const own = byId("own-profile");
    const report = byId("report");
    let shown = null;
    let asked = 0;
    let me = null;

    /** Opens a panel at once and fills it when the profile arrives. */
    async function load(panel, id, show) {
        const request = ++asked;
        const note = panel.querySelector(".profile-note");
        const details = panel.querySelectorAll(".profile-details");
        note.textContent = "Loading…";
        details.forEach(part => {
            part.hidden = true;
        });
        panel.querySelectorAll(".form-problem").forEach(problem => {
            problem.hidden = true;
        });
        if (!panel.open) {
            panel.showModal();
        }
        try {
            const profile = await api.profile(id);
            if (request === asked) {
                note.textContent = "";
                details.forEach(part => {
                    part.hidden = false;
                });
                show(profile);
            }
        } catch (problem) {
            if (request === asked) {
                note.textContent = problem.message;
            }
        }
    }

    // ---- Someone else ----

    function openPerson(id) {
        return id === people.myId ? openMe() : load(person, id, showPerson);
    }

    function showPerson(profile) {
        shown = profile;
        const name = profile.nickname ?? profile.displayName;
        byId("person-face").replaceChildren(face(profile.id, name, { photo: profile.photoVersion, large: true }));
        byId("person-name").textContent = name;
        byId("person-username").textContent = profile.nickname ? `${profile.displayName}, ${profile.username}` : profile.username;
        byId("person-about").textContent = profile.about;
        byId("person-links").replaceChildren(...profile.links.map(({ label, address }) => element("li", {},
            element("a", { href: address, target: "_blank", rel: "noopener noreferrer nofollow" }, label, hidden(" (opens in a new tab)")),
            element("span", {}, new URL(address).host))));
        byId("person-blocked").hidden = !profile.blocked;
        byId("nickname-form").hidden = profile.blocked;
        byId("nickname").value = profile.nickname ?? "";
        byId("person-message").hidden = profile.blocked;
        byId("person-contact").hidden = profile.blocked && !profile.contact;
        byId("person-contact").textContent = profile.contact ? "Remove from contacts" : "Add to contacts";
        byId("person-block").textContent = profile.blocked ? "Unblock" : "Block";
    }

    /** Shows the new state of the open profile, and the page around it. */
    function changed(changes) {
        showPerson({ ...shown, ...changes });
        onPeople();
    }

    async function saveContact(nickname) {
        const contact = await api.saveContact(shown.id, nickname);
        people.putContact(contact);
        changed({ contact: true, nickname: contact.nickname });
    }

    byId("nickname-form").addEventListener("submit", event => {
        event.preventDefault();
        attempt("person-problem", async () => {
            await saveContact(byId("nickname").value);
            announce("Saved");
        });
    });
    byId("person-contact").addEventListener("click", () => attempt("person-problem", async () => {
        if (!shown.contact) {
            await saveContact("");
            return;
        }
        await api.removeContact(shown.id);
        people.removeContact(shown.id);
        changed({ contact: false, nickname: null });
    }));
    byId("person-message").addEventListener("click", () => attempt("person-problem", async () => {
        const conversation = await api.openPrivateChat(shown.id);
        closeAll();
        onOpen(conversation);
    }));
    byId("person-block").addEventListener("click", async () => {
        const { id, blocked } = shown;
        if (blocked) {
            attempt("person-problem", () => unblock(id));
        } else {
            askToBlock("Block");
        }
    });

    async function askToBlock(title) {
        const { id, displayName, nickname } = shown;
        const name = nickname ?? displayName;
        if (await confirm(title === "Block" ? `Block ${name}?` : title, `${title === "Block" ? "" : `Do you want to block ${name} too? `}`
            + "You won't be able to message each other, or see each other's photo, profile and when you're online. "
            + "They aren't told. In groups you share, you still see each other's messages.", "Block")) {
            await attempt("person-problem", async () => {
                await api.block(id);
                onPeople(true);
                await openPerson(id);
            });
        }
    }

    async function unblock(id) {
        await api.unblock(id);
        await onPeople(true);
        if (person.open) {
            await openPerson(id);
        }
    }

    // ---- Reporting ----

    byId("person-report").addEventListener("click", () => {
        byId("report-form").reset();
        byId("report-problem").hidden = true;
        byId("report-title").textContent = `Report ${shown.nickname ?? shown.displayName}`;
        report.showModal();
    });
    byId("report-form").addEventListener("submit", event => {
        event.preventDefault();
        const form = new FormData(event.target);
        attempt("report-problem", async () => {
            if (!form.get("reason")) {
                throw new Error("Choose a reason.");
            }
            await api.report(shown.id, form.get("reason"), form.get("note"));
            report.close();
            // Not awaited: the panel behind it stays usable if this is cancelled.
            if (shown.blocked) {
                announce("Report sent");
            } else {
                setTimeout(() => askToBlock("Report sent"));
            }
        });
    });

    // ---- My own ----

    const editor = createPhotoEditor({ onSave: async photo => showMyPhoto(await api.changePhoto(photo)) });

    function openMe() {
        return load(own, people.myId, profile => {
            byId("own-name").value = profile.displayName;
            byId("own-username").textContent = profile.username;
            byId("own-about").value = profile.about;
            byId("own-links").replaceChildren();
            profile.links.forEach(addLink);
            byId("own-blocked").hidden = people.blocked.length === 0;
            byId("own-blocked").textContent = `People you blocked (${people.blocked.length})`;
            showAboutLeft();
            showLinkButton();
            showMyPhoto(profile);
        });
    }

    function showMyPhoto(profile) {
        me = profile;
        byId("own-face").replaceChildren(face(me.id, me.displayName, { photo: me.photoVersion, large: true }));
        byId("own-photo").textContent = me.photoVersion ? "Change photo" : "Add a photo";
        byId("own-photo-remove").hidden = !me.photoVersion;
        onMe(me);
    }

    function addLink({ label = "", address = "" } = {}) {
        const row = element("li", {},
            element("input", { class: "form-control", "aria-label": "Link name", placeholder: "Name", maxlength: 30, value: label, autocomplete: "off" }),
            element("input", { class: "form-control", "aria-label": "Web address", placeholder: "https://…", maxlength: 300, value: address,
                type: "url", autocapitalize: "none", autocomplete: "off", spellcheck: "false" }),
            element("button", { type: "button", class: "icon-button", "aria-label": "Remove link", onclick: () => {
                row.remove();
                showLinkButton();
                byId("own-add-link").focus();
            } }, icon("close")));
        byId("own-links").append(row);
        return row;
    }

    function showLinkButton() {
        byId("own-add-link").hidden = byId("own-links").children.length >= MAX_LINKS;
    }

    function showAboutLeft() {
        const left = MAX_ABOUT - byId("own-about").value.length;
        byId("own-about-left").textContent = left <= 50 ? `${plural(left, "character", "characters")} left` : "";
    }

    byId("own-about").addEventListener("input", showAboutLeft);
    byId("own-add-link").addEventListener("click", () => {
        addLink().querySelector("input").focus();
        showLinkButton();
    });
    byId("own-photo").addEventListener("click", () => byId("own-photo-file").click());
    byId("own-photo-file").addEventListener("change", event => {
        const [file] = event.target.files;
        // Without this, choosing the same file again would not count as a change.
        event.target.value = "";
        if (file) {
            attempt("own-problem", () => editor.open(file));
        }
    });
    byId("own-photo-remove").addEventListener("click", () => attempt("own-problem", async () => {
        showMyPhoto(await api.removePhoto());
        byId("own-photo").focus();
    }));
    byId("own-form").addEventListener("submit", event => {
        event.preventDefault();
        attempt("own-problem", async () => {
            const links = [...byId("own-links").children]
                .map(row => [...row.querySelectorAll("input")].map(({ value }) => value.trim()))
                .filter(([label, address]) => label || address)
                .map(([label, address]) => ({ label, address: !address || address.includes("://") ? address : `https://${address}` }));
            onMe(await api.changeProfile({ displayName: byId("own-name").value, about: byId("own-about").value, links }));
            own.close();
            announce("Profile saved");
        });
    });

    // The panel steps aside so the page shows the new colours, and comes back with everything typed so far.
    byId("own-appearance").addEventListener("click", () => {
        own.close();
        onAppearance(() => {
            own.showModal();
            byId("own-appearance").focus();
        });
    });

    // ---- People I blocked ----

    byId("own-blocked").addEventListener("click", () => {
        showBlocked();
        byId("blocked").showModal();
    });

    function showBlocked() {
        byId("blocked-none").hidden = people.blocked.length > 0;
        byId("blocked-list").replaceChildren(...people.blocked.map(({ id, username, displayName }) => {
            const name = people.nameOf(id, displayName);
            return element("li", { class: "person" }, face(id, name, { small: true }),
                element("span", { class: "person-names" }, element("strong", {}, name), element("span", {}, username)),
                element("button", { type: "button", class: "btn btn-outline-secondary", onclick: () => attempt("blocked-problem", async () => {
                    await unblock(id);
                    showBlocked();
                    byId("own-blocked").hidden = people.blocked.length === 0;
                    byId("own-blocked").textContent = `People you blocked (${people.blocked.length})`;
                    byId("blocked-title").focus();
                }) }, "Unblock", hidden(` ${name}`)));
        }));
    }

    return { openPerson, openMe, unblock };
}
