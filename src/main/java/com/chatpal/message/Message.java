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

    @Column(nullable = false, updatable = false, length = MAX_LENGTH)
    private String content;

    @Column(nullable = false, updatable = false)
    private Instant sentAt;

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
}
