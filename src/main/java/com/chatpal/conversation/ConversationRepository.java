package com.chatpal.conversation;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByPrivateKey(String privateKey);

    /** Makes other senders wait until this transaction ends, so message numbers stay unique and in order. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Conversation> findLockedById(Long id);
}
