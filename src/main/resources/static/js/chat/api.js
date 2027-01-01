// Calls to ChatPal's JSON API.

const NO_ANSWER_AFTER = 30_000;

export class ApiError extends Error {
}

export function createApi(csrfToken) {
    async function request(method, path, body) {
        const isPhoto = body instanceof Blob;
        let response;
        try {
            response = await fetch(`/api${path}`, {
                method,
                headers: { "X-XSRF-TOKEN": csrfToken, ...(body && { "Content-Type": isPhoto ? "image/jpeg" : "application/json" }) },
                body: body && (isPhoto ? body : JSON.stringify(body)),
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
        profile: userId => request("GET", `/users/${userId}/profile`),
        changeProfile: profile => request("PUT", "/me/profile", profile),
        changePhoto: photo => request("PUT", "/me/photo", photo),
        removePhoto: () => request("DELETE", "/me/photo"),
        changeAppearance: appearance => request("PUT", "/me/appearance", appearance),
        contacts: () => request("GET", "/contacts"),
        saveContact: (userId, nickname) => request("PUT", `/contacts/${userId}`, { nickname }),
        removeContact: userId => request("DELETE", `/contacts/${userId}`),
        blocks: () => request("GET", "/blocks"),
        block: userId => request("PUT", `/blocks/${userId}`),
        unblock: userId => request("DELETE", `/blocks/${userId}`),
        report: (userId, reason, note) => request("POST", `/users/${userId}/report`, { reason, note }),
        archive: id => request("PUT", `/conversations/${id}/archive`),
        unarchive: id => request("DELETE", `/conversations/${id}/archive`),
        changeTheme: (id, theme) => request("PUT", `/conversations/${id}/theme`, { theme }),
        clearChat: id => request("DELETE", `/conversations/${id}/history`),
        editMessage: (id, content) => request("PATCH", `/messages/${id}`, { content }),
        deleteMessage: (id, audience) => request("DELETE", `/messages/${id}?for=${audience}`),
        messages: (id, range) => request("GET", `/conversations/${id}/messages?${new URLSearchParams(range)}`),
    };
}
