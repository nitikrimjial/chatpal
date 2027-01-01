package com.chatpal.email;

import java.util.Locale;
import java.util.regex.Pattern;

/** Rules for email addresses. Only plain letters are allowed, so no lookalike can pass for someone else's address. */
public final class EmailAddress {

    private static final int MAX_LENGTH = 254;
    private static final Pattern VALID = Pattern.compile(
            "(?=.{1,64}@)[a-z0-9!#$%&'*+/=?^_`{|}~-]+(\\.[a-z0-9!#$%&'*+/=?^_`{|}~-]+)*"
                    + "@([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+([a-z]{2,63}|xn--[a-z0-9-]{1,59})");

    private EmailAddress() {
    }

    /** The form an address is stored in, whatever was typed. */
    public static String normalize(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }

    public static boolean isValid(String email) {
        return email.length() <= MAX_LENGTH && VALID.matcher(normalize(email)).matches();
    }

    /** The part after the "@" of a valid address. */
    public static String domain(String email) {
        return email.substring(email.lastIndexOf('@') + 1);
    }

    /** The part before the "@" of a valid address. */
    public static String name(String email) {
        return email.substring(0, email.lastIndexOf('@'));
    }
}
