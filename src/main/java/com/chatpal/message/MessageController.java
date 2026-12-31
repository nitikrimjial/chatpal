package com.chatpal.message;

import com.chatpal.security.CurrentUser;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MessageController {

    private final MessageService messages;

    public MessageController(MessageService messages) {
        this.messages = messages;
    }

    @GetMapping("/api/conversations/{id}/messages")
    public List<MessageView> history(@AuthenticationPrincipal CurrentUser current, @PathVariable long id,
            @RequestParam(required = false) Long beforeSeq, @RequestParam(required = false) Long afterSeq,
            @RequestParam(defaultValue = "30") int limit) {
        return messages.history(id, current.id(), beforeSeq, afterSeq, limit);
    }
}
