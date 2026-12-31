package com.chatpal.presence;

import com.chatpal.security.CurrentUser;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/** Tells {@link PresenceService} when a page connects or goes away. */
@Component
public class PresenceListener {

    private final PresenceService presence;

    public PresenceListener(PresenceService presence) {
        this.presence = presence;
    }

    @EventListener
    void connected(SessionConnectedEvent event) {
        presence.connected(CurrentUser.of(event.getUser()).id(),
                SimpMessageHeaderAccessor.getSessionId(event.getMessage().getHeaders()));
    }

    @EventListener
    void disconnected(SessionDisconnectEvent event) {
        presence.disconnected(CurrentUser.of(event.getUser()).id(), event.getSessionId());
    }
}
