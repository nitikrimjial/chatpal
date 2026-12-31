package com.chatpal.conversation;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ConversationMemberRepository extends JpaRepository<ConversationMember, MemberId> {

    /** Everyone in the given conversations, those who joined first coming first. */
    @Query("""
            select m from ConversationMember m join fetch m.user
            where m.id.conversationId in :conversationIds
            order by m.joinedAt, m.id.userId
            """)
    List<ConversationMember> findAllIn(Collection<Long> conversationIds);

    @Query("select m.user.username from ConversationMember m where m.id.conversationId = :conversationId")
    List<String> findUsernamesIn(long conversationId);

    /** Everyone who shares a conversation with this user. */
    @Query("""
            select distinct m.user.username from ConversationMember m
            where m.id.userId <> :userId and m.id.conversationId in
                (select own.id.conversationId from ConversationMember own where own.id.userId = :userId)
            """)
    List<String> findUsernamesOfContacts(long userId);

    /** Moves a read position forward. Returns 0 if they had already read this far or are not a member. */
    @Modifying
    @Query("""
            update ConversationMember m set m.lastReadSeq = :seq
            where m.id.conversationId = :conversationId and m.id.userId = :userId and m.lastReadSeq < :seq
            """)
    int moveReadPosition(long conversationId, long userId, long seq);
}
