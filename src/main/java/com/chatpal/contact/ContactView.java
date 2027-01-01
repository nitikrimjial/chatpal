package com.chatpal.contact;

import com.chatpal.user.User;

/** An entry in someone's own list of contacts or blocked people. The nickname is null if they use the person's own name. */
public record ContactView(long id, String username, String displayName, int photoVersion, String nickname) {

    static ContactView of(User person, String nickname) {
        return new ContactView(person.getId(), person.getUsername(), person.getDisplayName(), person.getPhotoVersion(), nickname);
    }

    /** After a block, only the name is left. */
    static ContactView hidden(User person, String nickname) {
        return new ContactView(person.getId(), person.getUsername(), person.getDisplayName(), 0, nickname);
    }
}
