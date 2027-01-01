package com.chatpal.message;

import com.chatpal.common.Times;
import com.chatpal.conversation.Conversation;
import com.chatpal.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "messages")
public class Message {

    public static final int MAX_LENGTH = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false, updatable = false)
    private Conversation conversation;

    @Column(nullable = false, updatable = false)
    private long seq;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false, updatable = false)
    private User sender;

    /** Empty once the message is deleted. */
    @Column(nullable = false, length = MAX_LENGTH)
    private String content;

    @Column(nullable = false, updatable = false)
    private Instant sentAt;

    private Instant editedAt;

    private Instant deletedAt;

    protected Message() {
    }

    /** Takes the conversation's next message number; see {@link Conversation#nextSeq}. */
    public Message(Conversation conversation, User sender, String content) {
        this.conversation = conversation;
        this.seq = conversation.nextSeq();
        this.sender = sender;
        this.content = content;
        this.sentAt = Times.now();
    }

    public void edit(String newContent) {
        content = newContent;
        editedAt = Times.now();
    }

    /** The row stays, because unread counts and read positions depend on unbroken message numbers. */
    public void delete() {
        content = "";
        editedAt = null;
        deletedAt = Times.now();
    }

    public Long getId() {
        return id;
    }

    public Conversation getConversation() {
        return conversation;
    }

    public long getSeq() {
        return seq;
    }

    public User getSender() {
        return sender;
    }

    public String getContent() {
        return content;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    /** Null if the text was never changed. */
    public Instant getEditedAt() {
        return editedAt;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }
}
