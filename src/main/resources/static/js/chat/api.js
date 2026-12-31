// Calls to ChatPal's JSON API.

const NO_ANSWER_AFTER = 30_000;

export class ApiError extends Error {
}

export function createApi(csrfToken) {
    async function request(method, path, body) {
        let response;
        try {
            response = await fetch(`/api${path}`, {
                method,
                headers: { "X-XSRF-TOKEN": csrfToken, ...(body && { "Content-Type": "application/json" }) },
                body: body && JSON.stringify(body),
                signal: AbortSignal.timeout(NO_ANSWER_AFTER),
            });
        } catch {
            throw new ApiError("ChatPal can't be reached. Check your connection and try again.");
        }
        if (response.status === 401) {
            location.assign("/login");
            // Nothing more to do here: the page is about to change.
            return new Promise(() => {});
        }
        if (response.ok) {
            return response.status === 204 ? null : response.json();
        }
        const problem = await response.json().catch(() => null);
        throw new ApiError(problem?.detail ?? (response.status === 403
            ? "This page is out of date. Reload it and try again."
            : "ChatPal couldn't do that. Wait a moment and try again."));
    }

    return {
        conversations: () => request("GET", "/conversations"),
        findPeople: text => request("GET", `/users?${new URLSearchParams({ q: text })}`),
        openPrivateChat: userId => request("POST", "/conversations/private", { userId }),
        createGroup: (name, memberIds) => request("POST", "/conversations/group", { name, memberIds }),
        rename: (id, name) => request("PATCH", `/conversations/${id}`, { name }),
        addMembers: (id, userIds) => request("POST", `/conversations/${id}/members`, { userIds }),
        removeMember: (id, userId) => request("DELETE", `/conversations/${id}/members/${userId}`),
        messages: (id, range) => request("GET", `/conversations/${id}/messages?${new URLSearchParams(range)}`),
    };
}
