package com.chatpal.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** A code that was emailed, and what happens once it is entered. */
@Entity
@Table(name = "email_codes")
public class EmailCode {

    public enum Purpose {
        REGISTER, ADD_EMAIL, RESET
    }

    /** Random, and only known to the browser that asked for the code. */
    @Id
    @Column(length = 43)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10, columnDefinition = "varchar(10)")
    private Purpose purpose;

    @Column(nullable = false, updatable = false, length = 254)
    private String email;

    @Column(updatable = false)
    private Long userId;

    @Column(updatable = false, length = 30)
    private String username;

    @Column(updatable = false, length = 60)
    private String displayName;

    @Column(updatable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false, length = 43)
    private String codeHash;

    @Column(nullable = false)
    private int tries;

    @Column(nullable = false)
    private Instant sentAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected EmailCode() {
    }

    private EmailCode(Purpose purpose, String email) {
        this.purpose = purpose;
        this.email = email;
    }

    /** Holds the new account's details until its owner has shown that the address is theirs. */
    static EmailCode toRegister(String email, String username, String displayName, String passwordHash) {
        EmailCode code = new EmailCode(Purpose.REGISTER, email);
        code.username = username;
        code.displayName = displayName;
        code.passwordHash = passwordHash;
        return code;
    }

    static EmailCode toAddEmail(String email, long userId) {
        EmailCode code = new EmailCode(Purpose.ADD_EMAIL, email);
        code.userId = userId;
        return code;
    }

    static EmailCode toResetPassword(String email) {
        return new EmailCode(Purpose.RESET, email);
    }

    void start(String id, Instant now) {
        this.id = id;
        this.createdAt = now;
    }

    /** Replaces the previous code, which also gives back the tries. */
    void renew(String codeHash, Instant now) {
        this.codeHash = codeHash;
        this.sentAt = now;
        this.tries = 0;
    }

    public String getId() {
        return id;
    }

    public Purpose getPurpose() {
        return purpose;
    }

    public String getEmail() {
        return email;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    String getCodeHash() {
        return codeHash;
    }

    Instant getSentAt() {
        return sentAt;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
