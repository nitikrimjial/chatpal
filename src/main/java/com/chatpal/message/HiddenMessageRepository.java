package com.chatpal.message;

import java.util.Collection;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface HiddenMessageRepository extends JpaRepository<HiddenMessage, HiddenMessageId> {

    /** Which of these messages the user has hidden. */
    @Query("select h.id.messageId from HiddenMessage h where h.id.userId = :userId and h.id.messageId in :messageIds")
    Set<Long> findHiddenFrom(long userId, Collection<Long> messageIds);

    /** Who has hidden this message. */
    @Query("select h.id.userId from HiddenMessage h where h.id.messageId = :messageId")
    Set<Long> findWhoHid(long messageId);
}
