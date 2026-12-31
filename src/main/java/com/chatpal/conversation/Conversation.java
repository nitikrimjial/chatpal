package com.chatpal.conversation;

import com.chatpal.common.Times;
import com.chatpal.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A private chat between two people, or a named group. */
@Entity
@Table(name = "conversations")
public class Conversation {

    public static final int MAX_NAME_LENGTH = 100;
    public static final int MAX_MEMBERS = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, updatable = false, length = 10)
    private ConversationType type;

    @Column(length = MAX_NAME_LENGTH)
    private String name;

    @Column(updatable = false, length = 41)
    private String privateKey;

    @Column(nullable = false)
    private long lastSeq;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false, updatable = false)
    private User createdBy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Conversation() {
    }

    private Conversation(ConversationType type, String name, String privateKey, User createdBy) {
        this.type = type;
        this.name = name;
        this.privateKey = privateKey;
        this.createdBy = createdBy;
        this.createdAt = Times.now();
    }

    /** Both users must already be saved, because their ids form the key that keeps the chat unique. */
    public static Conversation privateChat(User creator, User other) {
        return new Conversation(ConversationType.PRIVATE, null, privateKeyFor(creator.getId(), other.getId()), creator);
    }

    public static Conversation group(String name, User creator) {
        return new Conversation(ConversationType.GROUP, name, null, creator);
    }

    /** The same key for a pair of users, whichever order they are given in. */
    public static String privateKeyFor(long userId, long otherUserId) {
        if (userId == otherUserId) {
            throw new IllegalArgumentException("A private chat needs two different users");
        }
        return Math.min(userId, otherUserId) + ":" + Math.max(userId, otherUserId);
    }

    /**
     * Hands out the number for the next message. Load the conversation with
     * {@link ConversationRepository#findLockedById} first, or two messages could get the same number.
     */
    public long nextSeq() {
        return ++lastSeq;
    }

    public void rename(String newName) {
        name = newName;
    }

    public Long getId() {
        return id;
    }

    public ConversationType getType() {
        return type;
    }

    /** Null for private chats, which are shown under the other person's name. */
    public String getName() {
        return name;
    }

    public String getPrivateKey() {
        return privateKey;
    }

    public long getLastSeq() {
        return lastSeq;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
