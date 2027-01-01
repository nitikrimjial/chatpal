package com.chatpal.message;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** A message that someone deleted only for themselves. */
@Entity
@Table(name = "hidden_messages")
public class HiddenMessage {

    @EmbeddedId
    private HiddenMessageId id;

    protected HiddenMessage() {
    }

    HiddenMessage(long userId, long messageId) {
        this.id = new HiddenMessageId(userId, messageId);
    }
}
