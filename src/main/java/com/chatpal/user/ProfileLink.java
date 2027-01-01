package com.chatpal.user;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.net.URI;
import java.net.URISyntaxException;

/** A website someone shows on their profile. */
@Embeddable
public record ProfileLink(@Column(nullable = false, length = MAX_LABEL) String label,
        @Column(nullable = false, length = MAX_ADDRESS) String address) {

    public static final int MAX_LABEL = 30;
    public static final int MAX_ADDRESS = 300;

    /** Only ordinary websites: other kinds of address could run scripts or hide where they lead. */
    public static boolean isWebsite(String address) {
        if (address == null || address.length() > MAX_ADDRESS) {
            return false;
        }
        try {
            URI uri = new URI(address);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getHost().contains(".")
                    && uri.getRawUserInfo() == null;
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
