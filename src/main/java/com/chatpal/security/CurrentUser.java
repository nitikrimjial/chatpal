package com.chatpal.security;

import org.springframework.security.core.AuthenticatedPrincipal;

/** The logged-in user, as read from their token. */
public record CurrentUser(long id, String username) implements AuthenticatedPrincipal {

    @Override
    public String getName() {
        return username;
    }
}
