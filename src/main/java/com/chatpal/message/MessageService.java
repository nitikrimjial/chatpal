package com.chatpal.message;

import com.chatpal.common.ApiException;
import com.chatpal.conversation.ConversationService;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessageService {

    private static final int MAX_PAGE = 100;

    private final MessageRepository messages;
    private final ConversationService conversations;

    public MessageService(MessageRepository messages, ConversationService conversations) {
        this.messages = messages;
        this.conversations = conversations;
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
