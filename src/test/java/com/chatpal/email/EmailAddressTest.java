package com.chatpal.email;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EmailAddressTest {

    @ParameterizedTest
    @ValueSource(strings = {"asha@example.com", "asha.k+chat@mail.example.co.in", "a_b-c@example.org", "x@example.xn--h2brj9c"})
    void acceptsRealAddresses(String email) {
        assertThat(EmailAddress.isValid(email)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "asha", "asha@", "@example.com", "asha@example", "asha@@example.com", "a b@example.com",
            ".asha@example.com", "asha.@example.com", "as..ha@example.com", "asha@-example.com", "asha@example..com",
            "ashá@example.com", "asha@exámple.com", "asha@example.com\nBcc: x@example.com", "asha@127.0.0.1", "<asha@example.com>"})
    void rejectsEverythingElse(String email) {
        assertThat(EmailAddress.isValid(email)).isFalse();
    }

    @Test
    void rejectsAddressesTooLongToExist() {
        assertThat(EmailAddress.isValid("a".repeat(65) + "@example.com")).isFalse();
        assertThat(EmailAddress.isValid("a@" + "example.".repeat(40) + "com")).isFalse();
    }

    @Test
    void ignoresCaseAndSpacesAround() {
        assertThat(EmailAddress.normalize("  Asha@Example.COM ")).isEqualTo("asha@example.com");
        assertThat(EmailAddress.normalize(null)).isEmpty();
    }

    @Test
    void knowsTheDomain() {
        assertThat(EmailAddress.domain("asha@mail.example.com")).isEqualTo("mail.example.com");
    }
}
