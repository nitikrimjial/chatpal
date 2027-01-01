package com.chatpal.conversation;

import com.chatpal.common.Theme;
import com.chatpal.common.Times;
import com.chatpal.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

/** One user's place in one conversation: their role and how far they have read. */
// Updates only what changed. Otherwise making someone admin could undo a read position saved at the same moment.
@DynamicUpdate
@Entity
@Table(name = "conversation_members")
public class ConversationMember implements Persistable<MemberId> {

    @EmbeddedId
    private MemberId id;

    @MapsId("conversationId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id")
    private Conversation conversation;

    @MapsId("userId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private MemberRole role;

    @Column(nullable = false)
    private long lastReadSeq;

    @Column(nullable = false, updatable = false)
    private Instant joinedAt;

    private Instant archivedAt;

    /** The number of the last message from before the user deleted the chat. Null if they never did. */
    private Long clearedSeq;

    /** The name of the theme this member gave the conversation. Null for the same as the rest of the app. */
    @Column(length = 20)
    private String theme;

    // The id is known before saving, so Spring Data needs to be told whether this is an insert.
    @Transient
    private boolean isNew = true;

    protected ConversationMember() {
    }

    /** Both the conversation and the user must already be saved. */
    public ConversationMember(Conversation conversation, User user, MemberRole role) {
        this.id = new MemberId(conversation.getId(), user.getId());
        this.conversation = conversation;
        this.user = user;
        this.role = role;
        this.joinedAt = Times.now();
    }

    /** Moves the read position forward, never backwards and never past the newest message. */
    public void markReadUpTo(long seq) {
        lastReadSeq = Math.max(lastReadSeq, Math.min(seq, conversation.getLastSeq()));
    }

    /** Messages that arrive later do not take it out of the archive. */
    public void setArchived(boolean archived) {
        archivedAt = archived ? Times.now() : null;
    }

    /** Deletes the chat on this member's side. The read position stays, or the other person's ticks would say "read". */
    public void clear() {
        clearedSeq = conversation.getLastSeq();
        archivedAt = null;
    }

    public void makeAdmin() {
        role = MemberRole.ADMIN;
    }

    @Override
    public MemberId getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostPersist
    @PostLoad
    void markSaved() {
        isNew = false;
    }

    public Conversation getConversation() {
        return conversation;
    }

    public User getUser() {
        return user;
    }

    public MemberRole getRole() {
        return role;
    }

    /** Null for the same as the rest of the app. */
    public Theme getTheme() {
        return Theme.of(theme);
    }

    public void setTheme(Theme theme) {
        this.theme = theme == null ? null : theme.name();
    }

    public boolean isArchived() {
        return archivedAt != null;
    }

    /** Messages up to this number no longer exist for this member. */
    public long getClearedSeq() {
        return clearedSeq == null ? 0 : clearedSeq;
    }

    public long getLastReadSeq() {
        return lastReadSeq;
    }
}
