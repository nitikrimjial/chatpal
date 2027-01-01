package com.chatpal.contact;

import jakarta.persistence.Embeddable;
import java.io.Serializable;

@Embeddable
public record ContactId(Long ownerId, Long personId) implements Serializable {
}
