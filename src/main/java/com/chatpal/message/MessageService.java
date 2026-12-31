package com.chatpal.message;

import com.chatpal.common.ApiException;
import com.chatpal.common.ChatEvent;
import com.chatpal.common.LiveEvents;
import com.chatpal.conversation.ConversationMember;
import com.chatpal.conversation.ConversationMemberRepository;
import com.chatpal.conversation.ConversationService;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessageService {

    private static final int MAX_PAGE = 100;
    private static final int MAX_CLIENT_ID = 64;

    private final MessageRepository messages;
    private final ConversationService conversations;
    private final ConversationMemberRepository members;
    private final LiveEvents events;

    public MessageService(MessageRepository messages, ConversationService conversations, ConversationMemberRepository members,
            LiveEvents events) {
        this.messages = messages;
        this.conversations = conversations;
        this.members = members;
        this.events = events;
    }

    /** Saves a message and sends it to every member. The sender has then read everything up to it. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void send(long conversationId, long senderId, String content, String clientId) {
        String text = content == null ? "" : content.strip();
        if (text.isEmpty()) {
            throw ApiException.badRequest("Write a message first.");
        }
        if (text.length() > Message.MAX_LENGTH) {
            throw ApiException.badRequest("Use " + Message.MAX_LENGTH + " characters or fewer.");
        }
        if (clientId != null && clientId.length() > MAX_CLIENT_ID) {
            throw ApiException.badRequest("The clientId is too long.");
        }
        ConversationMember sender = conversations.lock(conversationId, senderId);
        Message message = messages.save(new Message(sender.getConversation(), sender.getUser(), text));
        members.moveReadPosition(conversationId, senderId, message.getSeq());
        events.send(members.findUsernamesIn(conversationId),
                new ChatEvent(ChatEvent.Type.MESSAGE, new SentMessage(MessageView.of(message), clientId)));
    }

    /**
     * One page of a conversation, oldest message first. Reads the messages just before {@code beforeSeq} or just
     * after {@code afterSeq}, and the newest ones if neither is given.
     */
    @Transactional(readOnly = true)
    public List<MessageView> history(long conversationId, long userId, Long beforeSeq, Long afterSeq, int limit) {
        if (limit < 1) {
            throw ApiException.badRequest("The limit must be at least 1.");
        }
        if (beforeSeq != null && afterSeq != null) {
            throw ApiException.badRequest("Use beforeSeq or afterSeq, not both.");
        }
        conversations.requireMember(conversationId, userId);

        Limit page = Limit.of(Math.min(limit, MAX_PAGE));
        List<Message> found = afterSeq != null
                ? messages.findByConversationIdAndSeqGreaterThanOrderBySeqAsc(conversationId, afterSeq, page)
                : messages.findByConversationIdAndSeqLessThanOrderBySeqDesc(
                        conversationId, beforeSeq == null ? Long.MAX_VALUE : beforeSeq, page).reversed();
        return found.stream().map(MessageView::of).toList();
    }
}
