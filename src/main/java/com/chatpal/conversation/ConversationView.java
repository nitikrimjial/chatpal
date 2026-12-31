package com.chatpal.conversation;

import com.chatpal.message.Message;
import com.chatpal.message.MessageView;
import java.time.Instant;
import java.util.List;
import java.util.function.LongPredicate;

/**
 * A conversation as one of its members sees it.
 *
 * @param title the group's name, or the other person's name in a private chat
 * @param lastMessage null until something is said
 */
public record ConversationView(long id, ConversationType type, String title, long lastSeq, long unread,
        MessageView lastMessage, Instant createdAt, List<Member> members) {

    public record Member(long userId, String username, String displayName, MemberRole role, long lastReadSeq,
            boolean online, Instant lastSeenAt) {

        static Member of(ConversationMember member, LongPredicate isOnline) {
            return new Member(member.getUser().getId(), member.getUser().getUsername(), member.getUser().getDisplayName(),
                    member.getRole(), member.getLastReadSeq(), isOnline.test(member.getUser().getId()),
                    member.getUser().getLastSeenAt());
        }
    }

    static ConversationView of(Conversation conversation, List<ConversationMember> members, Message lastMessage, long viewerId,
            LongPredicate isOnline) {
        String title = conversation.getName();
        long lastRead = 0;
        for (ConversationMember member : members) {
            if (member.getUser().getId() == viewerId) {
                lastRead = member.getLastReadSeq();
            } else if (conversation.getType() == ConversationType.PRIVATE) {
                title = member.getUser().getDisplayName();
            }
        }
        return new ConversationView(conversation.getId(), conversation.getType(), title, conversation.getLastSeq(),
                conversation.getLastSeq() - lastRead, lastMessage == null ? null : MessageView.of(lastMessage),
                conversation.getCreatedAt(),
                members.stream().map(member -> Member.of(member, isOnline)).toList());
    }
}
