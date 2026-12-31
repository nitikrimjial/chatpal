package com.chatpal.conversation;

import jakarta.persistence.Embeddable;
import java.io.Serializable;

@Embeddable
public record MemberId(Long conversationId, Long userId) implements Serializable {
}
