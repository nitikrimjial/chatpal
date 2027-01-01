package com.chatpal.user;

import com.chatpal.common.ApiException;
import com.chatpal.common.ChatEvent;
import com.chatpal.common.LiveEvents;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppearanceService {

    private final UserRepository users;
    private final LiveEvents events;

    public AppearanceService(UserRepository users, LiveEvents events) {
        this.users = users;
        this.events = events;
    }

    /** Only the person's own pages hear of it. */
    @Transactional
    public void change(long userId, Appearance appearance) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("This account no longer exists."));
        user.setAppearance(appearance);
        events.send(List.of(user.getUsername()), new ChatEvent(ChatEvent.Type.APPEARANCE, appearance));
    }
}
