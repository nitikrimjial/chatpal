package com.chatpal.message;

import com.chatpal.common.ApiException;
import com.chatpal.common.ChatEvent;
import com.chatpal.common.LiveEvents;
import com.chatpal.common.Times;
import com.chatpal.contact.BlockService;
import com.chatpal.conversation.Conversation;
import com.chatpal.conversation.ConversationMember;
import com.chatpal.conversation.ConversationMemberRepository;
import com.chatpal.conversation.ConversationService;
import com.chatpal.conversation.ConversationType;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessageService {

    /** Who a message is deleted for. */
    public enum Audience {
        ME, EVERYONE
    }

    private static final int MAX_PAGE = 100;
    private static final int MAX_CLIENT_ID = 64;
    private static final Duration EDITABLE_FOR = Duration.ofMinutes(15);

    private final MessageRepository messages;
    private final HiddenMessageRepository hiddenMessages;
    private final ConversationService conversations;
    private final ConversationMemberRepository members;
    private final LiveEvents events;
    private final BlockService blocks;

    public MessageService(MessageRepository messages, HiddenMessageRepository hiddenMessages, ConversationService conversations,
            ConversationMemberRepository members, LiveEvents events, BlockService blocks) {
        this.messages = messages;
        this.hiddenMessages = hiddenMessages;
        this.conversations = conversations;
        this.members = members;
        this.events = events;
        this.blocks = blocks;
    }

    /** Saves a message and sends it to every member. The sender has then read everything up to it. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void send(long conversationId, long senderId, String content, String clientId) {
        String text = requireText(content);
        if (clientId != null && clientId.length() > MAX_CLIENT_ID) {
            throw ApiException.badRequest("The clientId is too long.");
        }
        ConversationMember sender = conversations.lock(conversationId, senderId);
        requireMayWrite(sender.getConversation(), senderId);
        Message message = messages.save(new Message(sender.getConversation(), sender.getUser(), text));
        members.moveReadPosition(conversationId, senderId, message.getSeq());
        events.send(members.findUsernamesIn(conversationId),
                new ChatEvent(ChatEvent.Type.MESSAGE, new SentMessage(MessageView.of(message, false), clientId)));
    }

    /** Changes the text of the user's own message. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void edit(long messageId, long userId, String content) {
        String text = requireText(content);
        Message message = lockMessage(messageId, userId);
        requireWriter(message, userId, "You can only edit your own messages.");
        if (message.isDeleted()) {
            throw ApiException.conflict("This message was deleted.");
        }
        if (message.getSentAt().plus(EDITABLE_FOR).isBefore(Times.now())) {
            throw ApiException.conflict("A message can only be edited for " + EDITABLE_FOR.toMinutes() + " minutes.");
        }
        requireMayWrite(message.getConversation(), userId);
        if (!message.getContent().equals(text)) {
            message.edit(text);
            announceChange(message);
        }
    }

    /** Deleting for everyone is only for the user's own messages, and removes the text for good. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(long messageId, long userId, Audience audience) {
        Message message = lockMessage(messageId, userId);
        if (audience == Audience.ME) {
            hiddenMessages.save(new HiddenMessage(userId, messageId));
            events.send(List.of(members.findUsernameOf(userId)), changed(message, true));
            return;
        }
        requireWriter(message, userId, "You can only delete your own messages for everyone.");
        if (!message.isDeleted()) {
            message.delete();
            announceChange(message);
        }
    }

    /** Takes the same lock as sending, so changes to a message and deleting its chat happen one after another. */
    private Message lockMessage(long messageId, long userId) {
        long conversationId = messages.findConversationIdOf(messageId).orElseThrow(MessageService::messageNotFound);
        ConversationMember member = conversations.lock(conversationId, userId);
        return messages.findById(messageId).filter(message -> message.getSeq() > member.getClearedSeq())
                .orElseThrow(MessageService::messageNotFound);
    }

    private void announceChange(Message message) {
        events.send(members.findUsernamesSeeing(message.getConversation().getId(), message.getId(), message.getSeq()),
                changed(message, false));
    }

    private static ChatEvent changed(Message message, boolean hidden) {
        return new ChatEvent(ChatEvent.Type.MESSAGE_CHANGED, MessageView.of(message, hidden));
    }

    private void requireMayWrite(Conversation conversation, long userId) {
        if (conversation.getType() == ConversationType.PRIVATE) {
            members.findOtherIdsIn(conversation.getId(), userId).forEach(otherId -> blocks.requireMayWrite(userId, otherId));
        }
    }

    private static void requireWriter(Message message, long userId, String otherwise) {
        if (message.getSender().getId() != userId) {
            throw ApiException.forbidden(otherwise);
        }
    }

    private static String requireText(String content) {
        String text = content == null ? "" : content.strip();
        if (text.isEmpty()) {
            throw ApiException.badRequest("Write a message first.");
        }
        if (text.length() > Message.MAX_LENGTH) {
            throw ApiException.badRequest("Use " + Message.MAX_LENGTH + " characters or fewer.");
        }
        return text;
    }

    private static ApiException messageNotFound() {
        return ApiException.notFound("This message no longer exists.");
    }

    /**
     * One page of a conversation, oldest message first. Reads the messages just before {@code beforeSeq} or just
     * after {@code afterSeq}, and the newest ones if neither is given. Never goes back to what the user has deleted.
     */
    @Transactional(readOnly = true)
    public List<MessageView> history(long conversationId, long userId, Long beforeSeq, Long afterSeq, int limit) {
        if (limit < 1) {
            throw ApiException.badRequest("The limit must be at least 1.");
        }
        if (beforeSeq != null && afterSeq != null) {
            throw ApiException.badRequest("Use beforeSeq or afterSeq, not both.");
        }
        long cleared = conversations.requireMember(conversationId, userId).getClearedSeq();

        Limit page = Limit.of(Math.min(limit, MAX_PAGE));
        List<Message> found = afterSeq != null
                ? messages.findByConversationIdAndSeqGreaterThanOrderBySeqAsc(conversationId, Math.max(afterSeq, cleared), page)
                : messages.findByConversationIdAndSeqGreaterThanAndSeqLessThanOrderBySeqDesc(
                        conversationId, cleared, beforeSeq == null ? Long.MAX_VALUE : beforeSeq, page).reversed();
        Set<Long> hidden = found.isEmpty() ? Set.of()
                : hiddenMessages.findHiddenFrom(userId, found.stream().map(Message::getId).toList());
        return found.stream().map(message -> MessageView.of(message, hidden.contains(message.getId()))).toList();
    }
}
