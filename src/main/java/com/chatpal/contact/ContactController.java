package com.chatpal.contact;

import com.chatpal.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/contacts")
public class ContactController {

    public record ContactForm(@Size(max = Contact.MAX_NICKNAME, message = "Use {max} characters or fewer") String nickname) {

        public ContactForm {
            nickname = nickname == null ? "" : nickname.strip();
        }
    }

    private final ContactService contacts;

    public ContactController(ContactService contacts) {
        this.contacts = contacts;
    }

    @GetMapping
    public List<ContactView> list(@AuthenticationPrincipal CurrentUser current) {
        return contacts.list(current.id());
    }

    @PutMapping("/{personId}")
    public ContactView save(@AuthenticationPrincipal CurrentUser current, @PathVariable long personId,
            @Valid @RequestBody ContactForm form) {
        return contacts.save(current.id(), personId, form.nickname());
    }

    @DeleteMapping("/{personId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal CurrentUser current, @PathVariable long personId) {
        contacts.remove(current.id(), personId);
    }
}
