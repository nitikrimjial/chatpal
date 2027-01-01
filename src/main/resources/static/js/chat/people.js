// My contacts, what I call them and who I blocked. No page elements here, so it can be tested on its own.

export class People {
    #contacts = new Map();
    #blocked = new Map();

    constructor(myId) {
        this.myId = myId;
    }

    load(contacts, blocked) {
        this.#contacts = new Map(contacts.map(person => [person.id, person]));
        this.#blocked = new Map(blocked.map(person => [person.id, person]));
    }

    /** What I call someone: my own name for them, or else theirs. */
    nameOf(id, theirName) {
        return this.#contacts.get(id)?.nickname ?? theirName;
    }

    putContact(contact) {
        this.#contacts.set(contact.id, contact);
    }

    removeContact(id) {
        this.#contacts.delete(id);
    }

    isBlocked(id) {
        return this.#blocked.has(id);
    }

    get blocked() {
        return [...this.#blocked.values()];
    }

    /** Contacts with this text in any of their names, sorted by the name I see. All of them for an empty text. */
    matching(text) {
        const wanted = text.trim().toLocaleLowerCase();
        return [...this.#contacts.values()]
            .filter(person => !this.isBlocked(person.id) && [person.nickname, person.displayName, person.username]
                .some(name => name?.toLocaleLowerCase().includes(wanted)))
            .sort((a, b) => this.nameOf(a.id, a.displayName).localeCompare(this.nameOf(b.id, b.displayName)));
    }

    applyProfile({ userId, displayName, photoVersion }) {
        const contact = this.#contacts.get(userId);
        if (contact) {
            Object.assign(contact, { displayName, photoVersion });
        }
    }
}
