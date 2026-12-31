package com.chatpal.security;

import java.security.Principal;
import org.springframework.security.core.AuthenticatedPrincipal;
import org.springframework.security.core.Authentication;

/** The logged-in user, as read from their token. */
public record CurrentUser(long id, String username) implements AuthenticatedPrincipal {

    /** The user behind a live connection. */
    public static CurrentUser of(Principal connection) {
        return (CurrentUser) ((Authentication) connection).getPrincipal();
    }

    @Override
    public String getName() {
        return username;
    }
}
