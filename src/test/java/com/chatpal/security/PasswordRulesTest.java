package com.chatpal.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordRulesTest {

    private final PasswordRules rules = new PasswordRules(password -> password.equals("qwertyuiop"));

    @Test
    void acceptsALongUnusualPassword() {
        assertThat(rules.problem("correct horse", "asha", "asha@example.com")).isEmpty();
    }

    @Test
    void needsTenCharacters() {
        assertThat(rules.problem("ninechars")).hasValue("Use at least 10 characters");
        assertThat(rules.problem("tenletters")).isEmpty();
        assertThat(rules.problem(null)).isPresent();
    }

    @Test
    void rejectsPasswordsTooLongToBeHashedInFull() {
        assertThat(rules.problem("a".repeat(72))).isEmpty();
        assertThat(rules.problem("प".repeat(25))).hasValueSatisfying(problem -> assertThat(problem).contains("too long"));
    }

    @Test
    void rejectsPasswordsBuiltFromTheAccountsOwnDetails() {
        assertThat(rules.problem("xxRaviSharma99", "ravisharma")).isPresent();
        assertThat(rules.problem("meera.k-2026!", "someone", "meera.k@example.com")).isPresent();
    }

    /** Otherwise someone called "Al" could not use any word with "al" in it. */
    @Test
    void ignoresVeryShortDetails() {
        assertThat(rules.problem("walking home", "al", "", null)).isEmpty();
    }

    @Test
    void rejectsLeakedPasswords() {
        assertThat(rules.problem("qwertyuiop")).hasValueSatisfying(problem -> assertThat(problem).contains("leak"));
    }
}
