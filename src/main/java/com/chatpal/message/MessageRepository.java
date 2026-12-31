package com.chatpal.message;

import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<Message, Long> {

    /** One page of older messages, for scrolling up through history. */
    List<Message> findByConversationIdAndSeqLessThanOrderBySeqDesc(Long conversationId, long seq, Limit limit);

    /** Messages that arrived after the given one, for catching up after a lost connection. */
    List<Message> findByConversationIdAndSeqGreaterThanOrderBySeqAsc(Long conversationId, long seq, Limit limit);
}
