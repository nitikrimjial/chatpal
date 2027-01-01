package com.chatpal.contact;

import jakarta.persistence.Embeddable;
import java.io.Serializable;

@Embeddable
public record BlockId(Long blockerId, Long blockedId) implements Serializable {
}
