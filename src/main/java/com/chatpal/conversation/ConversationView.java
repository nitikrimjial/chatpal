package com.chatpal.conversation;

import com.chatpal.common.Theme;
import com.chatpal.message.Message;
import com.chatpal.message.MessageView;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.function.LongPredicate;

/**
 * A conversation as one of its members sees it.
 *
 * @param title the group's name, or the other person's name in a private chat
 * @param theme the viewer's own choice, or null for the same as the rest of the app
 * @param lastMessage null until something is said, and after the viewer deleted the chat
 */
public record ConversationView(long id, ConversationType type, String title, long lastSeq, long unread,
        MessageView lastMessage, boolean archived, Theme theme, Instant createdAt, List<Member> members) {

    public record Member(long userId, String username, String displayName, int photoVersion, MemberRole role, long lastReadSeq,
            boolean online, Instant lastSeenAt) {

        /**
         * After a block, only the name is left. The read position then stays out of private chats, but a group's ticks
         * need it.
         */
        static Member of(ConversationMember member, LongPredicate isOnline, boolean hidden) {
            boolean showsReading = !hidden || member.getConversation().getType() == ConversationType.GROUP;
            return new Member(member.getUser().getId(), member.getUser().getUsername(), member.getUser().getDisplayName(),
                    hidden ? 0 : member.getUser().getPhotoVersion(),
                    member.getRole(), showsReading ? member.getLastReadSeq() : 0, !hidden && isOnline.test(member.getUser().getId()),
                    hidden ? null : member.getUser().getLastSeenAt());
        }
    }

    static ConversationView of(Conversation conversation, List<ConversationMember> members, Message lastMessage, long viewerId,
            boolean lastMessageHidden, LongPredicate isOnline, Set<Long> hidden) {
        String title = conversation.getName();
        long lastRead = 0;
        long cleared = 0;
        boolean archived = false;
        Theme theme = null;
        for (ConversationMember member : members) {
            if (member.getUser().getId() == viewerId) {
                cleared = member.getClearedSeq();
                lastRead = Math.max(member.getLastReadSeq(), cleared);
                archived = member.isArchived();
                theme = member.getTheme();
            } else if (conversation.getType() == ConversationType.PRIVATE) {
                title = member.getUser().getDisplayName();
            }
        }
        return new ConversationView(conversation.getId(), conversation.getType(), title, conversation.getLastSeq(),
                conversation.getLastSeq() - lastRead,
                lastMessage == null || lastMessage.getSeq() <= cleared ? null : MessageView.of(lastMessage, lastMessageHidden),
                archived, theme, conversation.getCreatedAt(),
                members.stream().map(member -> Member.of(member, isOnline, hidden.contains(member.getUser().getId()))).toList());
    }
}
