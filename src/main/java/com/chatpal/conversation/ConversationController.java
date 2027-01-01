package com.chatpal.conversation;

import com.chatpal.common.Theme;
import com.chatpal.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/conversations")
public class ConversationController {

    private static final String NAME_MISSING = "Enter a group name";
    private static final String NAME_TOO_LONG = "Use {max} characters or fewer";
    private static final String NOBODY_CHOSEN = "Choose at least one person";

    public record PrivateChatRequest(@NotNull(message = NOBODY_CHOSEN) Long userId) {
    }

    public record NewGroupRequest(
            @NotBlank(message = NAME_MISSING) @Size(max = Conversation.MAX_NAME_LENGTH, message = NAME_TOO_LONG) String name,
            @NotEmpty(message = NOBODY_CHOSEN) List<@NotNull(message = NOBODY_CHOSEN) Long> memberIds) {

        public NewGroupRequest {
            name = name == null ? "" : name.strip();
        }
    }

    public record RenameRequest(
            @NotBlank(message = NAME_MISSING) @Size(max = Conversation.MAX_NAME_LENGTH, message = NAME_TOO_LONG) String name) {

        public RenameRequest {
            name = name == null ? "" : name.strip();
        }
    }

    public record NewMembersRequest(@NotEmpty(message = NOBODY_CHOSEN) List<@NotNull(message = NOBODY_CHOSEN) Long> userIds) {
    }

    /** No theme means the same as the rest of the app. */
    public record ThemeRequest(Theme theme) {
    }

    private final ConversationService conversations;

    public ConversationController(ConversationService conversations) {
        this.conversations = conversations;
    }

    @GetMapping
    public List<ConversationView> list(@AuthenticationPrincipal CurrentUser current) {
        return conversations.list(current.id());
    }

    @PostMapping("/private")
    public ConversationView openPrivateChat(@AuthenticationPrincipal CurrentUser current,
            @Valid @RequestBody PrivateChatRequest request) {
        return conversations.openPrivateChat(current.id(), request.userId());
    }

    @PostMapping("/group")
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationView createGroup(@AuthenticationPrincipal CurrentUser current, @Valid @RequestBody NewGroupRequest request) {
        return conversations.createGroup(current.id(), request.name(), request.memberIds());
    }

    @PatchMapping("/{id}")
    public ConversationView rename(@AuthenticationPrincipal CurrentUser current, @PathVariable long id,
            @Valid @RequestBody RenameRequest request) {
        return conversations.renameGroup(id, current.id(), request.name());
    }

    @PostMapping("/{id}/members")
    public ConversationView addMembers(@AuthenticationPrincipal CurrentUser current, @PathVariable long id,
            @Valid @RequestBody NewMembersRequest request) {
        return conversations.addMembers(id, current.id(), request.userIds());
    }

    @PutMapping("/{id}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@AuthenticationPrincipal CurrentUser current, @PathVariable long id) {
        conversations.setArchived(id, current.id(), true);
    }

    @DeleteMapping("/{id}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unarchive(@AuthenticationPrincipal CurrentUser current, @PathVariable long id) {
        conversations.setArchived(id, current.id(), false);
    }

    @PutMapping("/{id}/theme")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeTheme(@AuthenticationPrincipal CurrentUser current, @PathVariable long id, @RequestBody ThemeRequest request) {
        conversations.setTheme(id, current.id(), request.theme());
    }

    @DeleteMapping("/{id}/history")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@AuthenticationPrincipal CurrentUser current, @PathVariable long id) {
        conversations.clear(id, current.id());
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@AuthenticationPrincipal CurrentUser current, @PathVariable long id, @PathVariable long userId) {
        conversations.removeMember(id, current.id(), userId);
    }
}
