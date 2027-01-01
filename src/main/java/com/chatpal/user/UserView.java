package com.chatpal.user;

/** What other people may know about a user. */
public record UserView(long id, String username, String displayName, int photoVersion) {

    public static UserView of(User user) {
        return new UserView(user.getId(), user.getUsername(), user.getDisplayName(), user.getPhotoVersion());
    }
}
