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

    @Query("select u.username from User u where u.id = :userId")
    String findUsernameOf(long userId);

    /** The members who can see a message: not those who deleted it for themselves, or the chat it was in. */
    @Query("""
            select m.user.username from ConversationMember m
            where m.id.conversationId = :conversationId and (m.clearedSeq is null or m.clearedSeq < :seq)
              and not exists (select h from HiddenMessage h where h.id.userId = m.id.userId and h.id.messageId = :messageId)
            """)
    List<String> findUsernamesSeeing(long conversationId, long messageId, long seq);

    @Query("select m.id.userId from ConversationMember m where m.id.conversationId = :conversationId and m.id.userId <> :userId")
    List<Long> findOtherIdsIn(long conversationId, long userId);

    /**
     * Who may see what a member is doing: everyone in a group, but in a private chat only someone without a block between
     * them. The member is always included, so the result is empty for outsiders.
     */
    @Query("""
            select m.user.username from ConversationMember m
            where m.id.conversationId = :conversationId
              and exists (select own from ConversationMember own
                  where own.id.conversationId = :conversationId and own.id.userId = :userId)
              and (m.conversation.type = GROUP or not exists (select b from Block b
                  where (b.id.blockerId = :userId and b.id.blockedId = m.id.userId)
                     or (b.id.blockedId = :userId and b.id.blockerId = m.id.userId)))
            """)
    List<String> findAudienceOf(long userId, long conversationId);

    /** Everyone who shares a conversation with this user, without anyone a block keeps apart from them. */
    @Query("""
            select distinct m.user.username from ConversationMember m
            where m.id.userId <> :userId and m.id.conversationId in
                (select own.id.conversationId from ConversationMember own where own.id.userId = :userId)
              and not exists (select b from Block b
                  where (b.id.blockerId = :userId and b.id.blockedId = m.id.userId)
                     or (b.id.blockedId = :userId and b.id.blockerId = m.id.userId))
            """)
    List<String> findChatPartnersOf(long userId);

    /** Moves a read position forward. Returns 0 if they had already read this far or are not a member. */
    @Modifying
    @Query("""
            update ConversationMember m set m.lastReadSeq = :seq
            where m.id.conversationId = :conversationId and m.id.userId = :userId and m.lastReadSeq < :seq
            """)
    int moveReadPosition(long conversationId, long userId, long seq);
}
