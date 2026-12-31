package com.chatpal.presence;

import com.chatpal.common.ChatEvent;
import com.chatpal.common.LiveEvents;
import com.chatpal.common.Times;
import com.chatpal.conversation.ConversationMemberRepository;
import com.chatpal.user.UserService;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Knows who is online, meaning they have at least one page open, and tells the people they share a conversation with.
 *
 * <p>Connections open and close at the same time on many threads. All changes are made one after another on a single
 * thread, so the last thing people hear about someone is always their real status. Someone only counts as offline
 * after a short delay, because reloading a page also closes its connection for a moment.
 */
@Service
public class PresenceService {

    private static final Logger log = LoggerFactory.getLogger(PresenceService.class);

    private final ConversationMemberRepository members;
    private final UserService users;
    private final LiveEvents events;
    private final Duration offlineDelay;

    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().name("presence").daemon().factory());
    private final Set<Long> online = ConcurrentHashMap.newKeySet();

    // Only used on the worker thread.
    private final Map<Long, Set<String>> openPages = new HashMap<>();
    private final Map<Long, Instant> leftAt = new HashMap<>();
    private final Set<String> closedPages = new HashSet<>();

    public PresenceService(ConversationMemberRepository members, UserService users, LiveEvents events,
            @Value("${chatpal.offline-delay}") Duration offlineDelay) {
        this.members = members;
        this.users = users;
        this.events = events;
        this.offlineDelay = offlineDelay;
    }

    public boolean isOnline(long userId) {
        return online.contains(userId);
    }

    public void connected(long userId, String pageId) {
        worker.execute(() -> {
            // Spring may report a short connection's end before its start.
            if (closedPages.remove(pageId)) {
                return;
            }
            openPages.computeIfAbsent(userId, id -> new HashSet<>()).add(pageId);
            leftAt.remove(userId);
            if (online.add(userId)) {
                announce(userId, null);
            }
        });
    }

    public void disconnected(long userId, String pageId) {
        Instant now = Times.now();
        worker.execute(() -> {
            Set<String> pages = openPages.get(userId);
            if (pages == null || !pages.remove(pageId)) {
                closedPages.add(pageId);
                worker.schedule(() -> closedPages.remove(pageId), 1, TimeUnit.MINUTES);
                return;
            }
            if (pages.isEmpty()) {
                openPages.remove(userId);
                leftAt.put(userId, now);
                worker.schedule(() -> goOffline(userId, now), offlineDelay.toMillis(), TimeUnit.MILLISECONDS);
            }
        });
    }

    private void goOffline(long userId, Instant since) {
        // Does nothing if they came back in the meantime.
        if (leftAt.remove(userId, since)) {
            try {
                users.recordLastSeen(userId, since);
            } catch (RuntimeException e) {
                log.warn("Could not save when a user was last seen", e);
            }
            online.remove(userId);
            announce(userId, since);
        }
    }

    private void announce(long userId, Instant lastSeenAt) {
        try {
            events.send(members.findUsernamesOfContacts(userId), new ChatEvent(ChatEvent.Type.PRESENCE,
                    new ChatEvent.Presence(userId, lastSeenAt == null, lastSeenAt)));
        } catch (RuntimeException e) {
            log.warn("Could not announce a change of online status", e);
        }
    }

    @PreDestroy
    void stop() {
        worker.shutdownNow();
    }
}
