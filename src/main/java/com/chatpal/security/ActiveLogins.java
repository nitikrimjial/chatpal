package com.chatpal.security;

public interface ActiveLogins {

    /** False once the account has ended its earlier logins, or is gone. */
    boolean isActive(Login login);
}
