package com.chatpal.message;

import jakarta.persistence.Embeddable;
import java.io.Serializable;

@Embeddable
public record HiddenMessageId(Long userId, Long messageId) implements Serializable {
}
