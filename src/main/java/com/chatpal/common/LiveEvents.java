package com.chatpal.common;

import java.util.Collection;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Sends events to every page these users have open. */
@Component
public class LiveEvents {

    private final SimpMessagingTemplate messaging;
    private final SimpUserRegistry connected;

    public LiveEvents(SimpMessagingTemplate messaging, SimpUserRegistry connected) {
        this.messaging = messaging;
        this.connected = connected;
    }

    /** Inside a transaction, waits until it is committed, so nobody hears about something that was not saved. */
    public void send(Collection<String> usernames, ChatEvent event) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            deliver(usernames, event);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deliver(usernames, event);
            }
        });
    }

    /** Sends an event to a single page. */
    public void answer(String username, String pageId, ChatEvent event) {
        messaging.convertAndSendToUser(username, "/queue/events", event, onlyTo(pageId));
    }

    private void deliver(Collection<String> usernames, ChatEvent event) {
        for (String username : usernames) {
            SimpUser user = connected.getUser(username);
            if (user != null) {
                user.getSessions().forEach(page -> answer(username, page.getId(), event));
            }
        }
    }

    /**
     * Each page gets a message of its own. Spring can send one message to all of a user's pages, but fails after the
     * first page when it also has to keep messages in order (setPreservePublishOrder).
     */
    private static MessageHeaders onlyTo(String pageId) {
        SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        headers.setSessionId(pageId);
        headers.setLeaveMutable(true);
        return headers.getMessageHeaders();
    }
}
