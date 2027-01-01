package com.chatpal.user;

import com.chatpal.common.Theme;
import com.chatpal.common.Times;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.hibernate.annotations.DynamicUpdate;

// Updates only what changed. Otherwise saving a profile could undo a password reset or login saved at the same moment.
@DynamicUpdate
@Entity
@Table(name = "users")
public class User {

    public static final int MAX_ABOUT = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false, length = 30)
    private String username;

    @Column(nullable = false, length = 60)
    private String displayName;

    /** What the person says about themselves. Null if nothing. */
    @Column(length = MAX_ABOUT)
    private String about;

    @ElementCollection
    @CollectionTable(name = "profile_links", joinColumns = @JoinColumn(name = "user_id"))
    @OrderColumn(name = "place")
    private List<ProfileLink> links = new ArrayList<>();

    /**
     * Goes up with every new photo. A removed photo turns it negative instead of back to 0, because browsers would take
     * the next photo for an old one that had the same version.
     */
    @Column(nullable = false)
    private int photoVersion;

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

    /** The name of a brightness. Null until the person chooses one. */
    @Column(length = 10)
    private String brightness;

    /** The name of a theme. Null until the person chooses one. */
    @Column(length = 20)
    private String theme;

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

    /** Without a choice, ChatPal looks as it did before there were themes. */
    public Appearance getAppearance() {
        return new Appearance(Objects.requireNonNullElse(Brightness.of(brightness), Brightness.LIGHT),
                Objects.requireNonNullElse(Theme.of(theme), Theme.SKY));
    }

    public void setAppearance(Appearance appearance) {
        brightness = appearance.brightness().name();
        theme = appearance.theme().name();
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

    public String getAbout() {
        return about == null ? "" : about;
    }

    public List<ProfileLink> getLinks() {
        return List.copyOf(links);
    }

    public void changeProfile(String displayName, String about, List<ProfileLink> links) {
        this.displayName = displayName;
        this.about = about.isEmpty() ? null : about;
        this.links.clear();
        this.links.addAll(links);
    }

    /** 0 if there is no photo. */
    public int getPhotoVersion() {
        return Math.max(0, photoVersion);
    }

    public void photoAdded() {
        photoVersion = Math.abs(photoVersion) + 1;
    }

    public void photoRemoved() {
        photoVersion = -Math.abs(photoVersion);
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
