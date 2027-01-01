package com.chatpal.contact;

import com.chatpal.common.Times;
import com.chatpal.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import java.time.Instant;

/** Someone a user keeps in their list. Only the user knows about it. */
@Entity
@Table(name = "contacts")
public class Contact {

    static final int MAX_NICKNAME = 60;

    @EmbeddedId
    private ContactId id;

    @MapsId("personId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "person_id")
    private User person;

    /** What the owner calls them. Null for their own name. */
    @Column(length = MAX_NICKNAME)
    private String nickname;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Contact() {
    }

    Contact(long ownerId, User person) {
        this.id = new ContactId(ownerId, person.getId());
        this.person = person;
        this.createdAt = Times.now();
    }

    public User getPerson() {
        return person;
    }

    public String getNickname() {
        return nickname;
    }

    void rename(String nickname) {
        this.nickname = nickname.isEmpty() ? null : nickname;
    }
}
