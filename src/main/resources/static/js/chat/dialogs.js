// What all panels share: closing, running actions and asking for confirmation.

const byId = id => document.getElementById(id);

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

let busy = false;

/** Runs an action, showing what went wrong inside the panel. Ignores further clicks until it is done. */
export async function attempt(problemId, action) {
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

export function confirm(title, text, action) {
    const panel = byId("confirm");
    byId("confirm-title").textContent = title;
    byId("confirm-text").textContent = text;
    byId("confirm-yes").textContent = action;
    panel.returnValue = "no";
    panel.showModal();
    return new Promise(resolve => panel.addEventListener("close", () => resolve(panel.returnValue === "yes"), { once: true }));
}

export function closeAll() {
    document.querySelectorAll("dialog[open]").forEach(panel => panel.close());
}
