package com.chatpal.contact;

import com.chatpal.common.ApiException;
import com.chatpal.common.ChatEvent;
import com.chatpal.common.LiveEvents;
import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** The people each user keeps in their list, and what they call them. */
@Service
public class ContactService {

    private static final int MAX_CONTACTS = 1000;

    private final ContactRepository contacts;
    private final UserRepository users;
    private final BlockService blocks;
    private final LiveEvents events;

    public ContactService(ContactRepository contacts, UserRepository users, BlockService blocks, LiveEvents events) {
        this.contacts = contacts;
        this.users = users;
        this.blocks = blocks;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ContactView> list(long ownerId) {
        Set<Long> hidden = blocks.hiddenFrom(ownerId);
        return contacts.findAllOf(ownerId).stream().map(contact -> view(contact, hidden)).toList();
    }

    /** Adds someone, or changes what an existing contact is called. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ContactView save(long ownerId, long personId, String nickname) {
        if (ownerId == personId) {
            throw ApiException.badRequest("Choose someone other than yourself.");
        }
        Map<Long, User> people = users.lockAll(Set.of(ownerId, personId));
        Contact contact = contacts.findById(new ContactId(ownerId, personId)).orElseGet(() -> {
            blocks.requireNoneBetween(ownerId, List.of(personId));
            if (contacts.countOf(ownerId) >= MAX_CONTACTS) {
                throw ApiException.conflict("You can have at most " + MAX_CONTACTS + " contacts.");
            }
            return contacts.save(new Contact(ownerId, people.get(personId)));
        });
        contact.rename(nickname);
        tell(people.get(ownerId));
        return view(contact, blocks.hiddenFrom(ownerId));
    }

    @Transactional
    public void remove(long ownerId, long personId) {
        contacts.deleteById(new ContactId(ownerId, personId));
        users.findById(ownerId).ifPresent(this::tell);
    }

    private static ContactView view(Contact contact, Set<Long> hidden) {
        User person = contact.getPerson();
        return hidden.contains(person.getId()) ? ContactView.hidden(person, contact.getNickname())
                : ContactView.of(person, contact.getNickname());
    }

    /** Contacts are private, so only the owner's own pages hear about them. */
    private void tell(User owner) {
        events.send(List.of(owner.getUsername()), new ChatEvent(ChatEvent.Type.PEOPLE, null));
    }
}
