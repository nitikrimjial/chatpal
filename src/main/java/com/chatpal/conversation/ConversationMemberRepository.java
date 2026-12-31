package com.chatpal.conversation;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ConversationMemberRepository extends JpaRepository<ConversationMember, MemberId> {

    /** Everyone in the given conversations, those who joined first coming first. */
    @Query("""
            select m from ConversationMember m join fetch m.user
            where m.id.conversationId in :conversationIds
            order by m.joinedAt, m.id.userId
            """)
    List<ConversationMember> findAllIn(Collection<Long> conversationIds);
}
