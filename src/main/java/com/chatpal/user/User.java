package com.chatpal.user;

import com.chatpal.common.Times;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false, length = 30)
    private String username;

    @Column(nullable = false, length = 60)
    private String displayName;

    /** Null for people who signed up with Google and never set a password. */
    @Column(length = 100)
    private String passwordHash;

    /** Google's permanent id for the person. Null if the account is not connected to Google. */
    private String googleId;

    /** In lowercase. Null for accounts from before ChatPal asked for one. */
    @Column(length = 254)
    private String email;

    /** Login tokens with another number than this one are no longer valid. */
    @Column(nullable = false)
    private int loginVersion;

    private Instant lastSeenAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected User() {
    }

    public User(String username, String displayName, String passwordHash) {
        this.username = username.toLowerCase(Locale.ROOT);
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.createdAt = Times.now();
    }

    public Long getId() {
        return id;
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

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getGoogleId() {
        return googleId;
    }

    void setGoogleId(String googleId) {
        this.googleId = googleId;
    }

    public int getLoginVersion() {
        return loginVersion;
    }

    /** Also ends every login made with the old password. */
    void changePassword(String newHash) {
        passwordHash = newHash;
        loginVersion++;
    }

    /** Null until the user has been online and left for the first time. */
    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    public void setLastSeenAt(Instant lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
