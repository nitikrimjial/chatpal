package com.chatpal.security;

/** What a login token says: who logged in, and the account's login version at that time. */
public record Login(CurrentUser user, int version) {
}
