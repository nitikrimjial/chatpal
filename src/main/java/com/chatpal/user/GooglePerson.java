package com.chatpal.user;

import com.chatpal.email.EmailAddress;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/**
 * Who Google says someone is.
 *
 * @param ownsEmail whether Google runs the mailbox and so knows who owns it today. Other addresses were only checked when
 *        the Google account was made, and may have passed to someone else since.
 */
record GooglePerson(String id, String email, boolean emailChecked, boolean ownsEmail, String name) {

    static GooglePerson of(OidcUser answer) {
        String email = EmailAddress.normalize(answer.getEmail());
        String company = answer.getClaimAsString("hd");
        return new GooglePerson(answer.getSubject(), email,
                Boolean.TRUE.equals(answer.getEmailVerified()) && EmailAddress.isValid(email),
                email.endsWith("@gmail.com") || company != null && !company.isBlank(),
                answer.getFullName() == null ? "" : answer.getFullName().strip());
    }
}
