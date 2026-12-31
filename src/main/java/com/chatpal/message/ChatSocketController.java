package com.chatpal.message;

import com.chatpal.common.ApiException;
import com.chatpal.common.ChatEvent;
import com.chatpal.common.LiveEvents;
import com.chatpal.conversation.ConversationService;
import com.chatpal.security.CurrentUser;
import java.security.Principal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Controller;

/** What pages send over their live connection. */
@Controller
public class ChatSocketController {

    private static final Logger log = LoggerFactory.getLogger(ChatSocketController.class);

    public record NewMessage(long conversationId, String content, String clientId) {
    }

    public record TypingNotice(long conversationId) {
    }

    public record ReadNotice(long conversationId, long seq) {
    }

    private final MessageService messages;
    private final ConversationService conversations;
    private final LiveEvents events;

    public ChatSocketController(MessageService messages, ConversationService conversations, LiveEvents events) {
        this.messages = messages;
        this.conversations = conversations;
        this.events = events;
    }

    /**
     * Pages ask this right after subscribing. Requests are handled in order, so the answer proves that the subscription
     * works and that whatever is saved from now on reaches the page.
     */
    @MessageMapping("/ready")
    void ready(Principal user, @Header(SimpMessageHeaderAccessor.SESSION_ID_HEADER) String pageId) {
        events.answer(user.getName(), pageId, new ChatEvent(ChatEvent.Type.READY, null));
    }

    @MessageMapping("/message.send")
    void send(@Payload NewMessage message, Principal user) {
        try {
            messages.send(message.conversationId(), CurrentUser.of(user).id(), message.content(), message.clientId());
        } catch (ApiException e) {
            refuse(user, message.clientId(), e.getMessage());
        } catch (RuntimeException e) {
            log.error("A message could not be saved", e);
            refuse(user, message.clientId(), "Your message could not be sent. Try again.");
        }
    }

    @MessageMapping("/typing")
    void typing(@Payload TypingNotice notice, Principal user) {
        conversations.showTyping(notice.conversationId(), CurrentUser.of(user));
    }

    @MessageMapping("/read")
    void read(@Payload ReadNotice notice, Principal user) {
        conversations.markRead(notice.conversationId(), CurrentUser.of(user).id(), notice.seq());
    }

    @MessageExceptionHandler(MessageConversionException.class)
    void unreadable(Principal user) {
        refuse(user, null, "This request could not be read.");
    }

    private void refuse(Principal user, String clientId, String detail) {
        events.send(List.of(user.getName()), new ChatEvent(ChatEvent.Type.ERROR, new ChatEvent.Refusal(clientId, detail)));
    }
}
