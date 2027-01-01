package com.chatpal.profile;

import com.chatpal.contact.Contact;
import com.chatpal.user.ProfileLink;
import com.chatpal.user.User;
import java.util.List;

/**
 * A person's profile as someone with an account sees it. Never add the email here.
 *
 * @param contact whether the person is in the viewer's contacts
 * @param nickname what the viewer calls them, or null
 * @param blocked whether the viewer blocked them, in which case only the names are left
 */
public record ProfileView(long id, String username, String displayName, int photoVersion, String about,
        List<ProfileLink> links, boolean contact, String nickname, boolean blocked) {

    /** The contact is the viewer's entry for this person, or null. */
    static ProfileView of(User user, Contact contact) {
        return new ProfileView(user.getId(), user.getUsername(), user.getDisplayName(), user.getPhotoVersion(),
                user.getAbout(), user.getLinks(), contact != null, contact == null ? null : contact.getNickname(), false);
    }

    static ProfileView ofBlocked(User user, Contact contact) {
        return new ProfileView(user.getId(), user.getUsername(), user.getDisplayName(), 0, "", List.of(),
                contact != null, contact == null ? null : contact.getNickname(), true);
    }
}
