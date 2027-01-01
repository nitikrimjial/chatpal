package com.chatpal.security;

@FunctionalInterface
public interface LeakedPasswords {

    /** True if the password is known from a data leak, which makes it one of the first an attacker tries. */
    boolean isKnown(String password);
}
