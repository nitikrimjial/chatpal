// Small helpers for the account pages. Everything also works with scripts off.

// Lets people check the password they typed.
for (const button of document.querySelectorAll(".show-password")) {
    const input = button.parentElement.querySelector("input");
    button.hidden = false;
    button.addEventListener("click", () => {
        const show = input.type === "password";
        input.type = show ? "text" : "password";
        button.textContent = show ? "Hide" : "Show";
        button.setAttribute("aria-label", show ? "Hide password" : "Show password");
    });
}

function showHelp(input, text, isProblem) {
    const help = document.getElementById(`${input.id}-help`);
    help.textContent = text;
    help.classList.toggle("field-problem", isProblem);
    input.classList.toggle("is-invalid", isProblem);
    input.toggleAttribute("aria-invalid", isProblem);
    if (isProblem) input.setAttribute("aria-invalid", "true");
}

// Counts down to a long enough password while it is typed.
const newPassword = document.querySelector("input[autocomplete=new-password]");
newPassword?.addEventListener("input", () => {
    const missing = 10 - [...newPassword.value].length;
    showHelp(newPassword, missing === 10 ? "At least 10 characters"
        : missing > 0 ? `${missing} more ${missing === 1 ? "character" : "characters"}` : "Long enough", false);
});

// Says whether a username is free before the form is sent.
const newUsername = document.querySelector("form[action^='/register'] #username");
if (newUsername) {
    let timer;
    const check = async () => {
        const typed = newUsername.value;
        if (!typed.trim()) return;
        try {
            const response = await fetch(`/register/username?${new URLSearchParams({ name: typed })}`);
            const problem = await response.text();
            if (response.ok && newUsername.value === typed) showHelp(newUsername, problem || "This username is free", problem !== "");
        } catch {
            // The server checks again when the form is sent.
        }
    };
    newUsername.addEventListener("input", () => {
        clearTimeout(timer);
        showHelp(newUsername, "Friends find you by this", false);
        timer = setTimeout(check, 500);
    });
}

// Shows how long to wait before another code can be sent.
const resend = document.getElementById("resend");
if (resend) {
    const ready = Date.now() + Number(resend.dataset.wait) * 1000;
    const label = resend.textContent;
    const update = () => {
        const left = Math.ceil((ready - Date.now()) / 1000);
        resend.disabled = left > 0;
        resend.textContent = left > 0 ? `${label} in ${left} s` : label;
        if (left > 0) setTimeout(update, 1000);
    };
    update();
}
