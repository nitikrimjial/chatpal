package com.chatpal.profile;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

/** A person's photo, kept apart from {@link com.chatpal.user.User} because it is rarely needed. */
@Entity
@Table(name = "profile_photos")
public class ProfilePhoto {

    static final int MAX_BYTES = 65_535;

    @Id
    private Long userId;

    @Lob
    @Column(nullable = false, length = MAX_BYTES)
    private byte[] image;

    protected ProfilePhoto() {
    }

    ProfilePhoto(long userId, byte[] image) {
        this.userId = userId;
        this.image = image;
    }

    byte[] getImage() {
        return image;
    }
}
