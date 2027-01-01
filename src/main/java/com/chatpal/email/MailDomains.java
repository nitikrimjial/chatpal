package com.chatpal.email;

public interface MailDomains {

    /** False only if it is certain that no email can arrive there, which usually means a typing mistake. */
    boolean canReceiveMail(String domain);
}
