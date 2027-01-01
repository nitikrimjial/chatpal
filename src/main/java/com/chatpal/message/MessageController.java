package com.chatpal.message;

import com.chatpal.security.CurrentUser;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MessageController {

    public record EditForm(String content) {
    }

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

    @PatchMapping("/api/messages/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void edit(@AuthenticationPrincipal CurrentUser current, @PathVariable long id, @RequestBody EditForm form) {
        messages.edit(id, current.id(), form.content());
    }

    @DeleteMapping(path = "/api/messages/{id}", params = "for=me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteForMe(@AuthenticationPrincipal CurrentUser current, @PathVariable long id) {
        messages.delete(id, current.id(), MessageService.Audience.ME);
    }

    @DeleteMapping(path = "/api/messages/{id}", params = "for=everyone")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteForEveryone(@AuthenticationPrincipal CurrentUser current, @PathVariable long id) {
        messages.delete(id, current.id(), MessageService.Audience.EVERYONE);
    }
}
