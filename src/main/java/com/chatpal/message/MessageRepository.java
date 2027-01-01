package com.chatpal.message;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MessageRepository extends JpaRepository<Message, Long> {

    /** One page of older messages, for scrolling up through history, but none up to the first number. */
    @EntityGraph(attributePaths = "sender")
    List<Message> findByConversationIdAndSeqGreaterThanAndSeqLessThanOrderBySeqDesc(Long conversationId, long after, long before,
            Limit limit);

    /** Messages that arrived after the given one, for catching up after a lost connection. */
    @EntityGraph(attributePaths = "sender")
    List<Message> findByConversationIdAndSeqGreaterThanOrderBySeqAsc(Long conversationId, long seq, Limit limit);

    /** The newest message of each conversation that has one. */
    @Query("""
            select m from Message m join fetch m.sender join m.conversation c
            where c.id in :conversationIds and m.seq = c.lastSeq
            """)
    List<Message> findNewestIn(Collection<Long> conversationIds);

    @Query("select m.conversation.id from Message m where m.id = :id")
    Optional<Long> findConversationIdOf(long id);

    /** Really removes messages, after everyone has deleted them. */
    @Modifying
    @Query("delete from Message m where m.conversation.id = :conversationId and m.seq <= :seq")
    void deleteUpTo(long conversationId, long seq);
}
