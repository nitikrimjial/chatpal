package com.chatpal.conversation;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByPrivateKey(String privateKey);

    /**
     * Everything in a user's chat list. A private chat with no messages yet is only listed for whoever started it, and a
     * deleted one only once there are new messages.
     */
    @Query("""
            select c from ConversationMember own join own.conversation c
            where own.id.userId = :userId
              and (c.type = GROUP or c.lastSeq > coalesce(own.clearedSeq, 0)
                  or (c.createdBy.id = :userId and own.clearedSeq is null))
            """)
    List<Conversation> findListedFor(long userId);

    /**
     * Makes other senders wait until this transaction ends, so message numbers stay unique and in order.
     * Changes to a group's members take the same lock. Written as SQL for the same reason as in
     * {@link com.chatpal.user.UserRepository#findLockedById}.
     */
    @Query(value = "select * from conversations where id = :id for update", nativeQuery = true)
    Optional<Conversation> findLockedById(Long id);
}
