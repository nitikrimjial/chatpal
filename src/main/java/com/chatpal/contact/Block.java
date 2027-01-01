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

/** One person blocking another. It keeps both from reaching the other, but only the blocker can undo it. */
@Entity
@Table(name = "blocks")
public class Block {

    @EmbeddedId
    private BlockId id;

    @MapsId("blockedId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "blocked_id")
    private User blocked;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Block() {
    }

    Block(long blockerId, User blocked) {
        this.id = new BlockId(blockerId, blocked.getId());
        this.blocked = blocked;
        this.createdAt = Times.now();
    }

    public User getBlocked() {
        return blocked;
    }
}
