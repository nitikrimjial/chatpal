package com.chatpal.profile;

import com.chatpal.common.ApiException;
import com.chatpal.common.ChatEvent;
import com.chatpal.common.LiveEvents;
import com.chatpal.contact.BlockService;
import com.chatpal.contact.Contact;
import com.chatpal.contact.ContactId;
import com.chatpal.contact.ContactRepository;
import com.chatpal.conversation.ConversationMemberRepository;
import com.chatpal.security.UseLimiter;
import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** What people show about themselves. */
@Service
public class ProfileService {

    private static final int MAX_PHOTOS_PER_HOUR = 10;

    private final UserRepository users;
    private final ProfilePhotoRepository photos;
    private final ContactRepository contacts;
    private final BlockService blocks;
    private final ConversationMemberRepository members;
    private final LiveEvents events;
    private final UseLimiter photoChanges;

    public ProfileService(UserRepository users, ProfilePhotoRepository photos, ContactRepository contacts,
            BlockService blocks, ConversationMemberRepository members, LiveEvents events, Clock clock) {
        this.users = users;
        this.photos = photos;
        this.contacts = contacts;
        this.blocks = blocks;
        this.members = members;
        this.events = events;
        this.photoChanges = new UseLimiter(clock, Duration.ofHours(1), MAX_PHOTOS_PER_HOUR);
    }

    @Transactional(readOnly = true)
    public ProfileView find(long viewerId, long personId) {
        User person = users.findById(personId).orElseThrow(ProfileService::noSuchPerson);
        Contact contact = contacts.findById(new ContactId(viewerId, personId)).orElse(null);
        if (blocks.hasBlocked(viewerId, personId)) {
            return ProfileView.ofBlocked(person, contact);
        }
        if (blocks.hasBlocked(personId, viewerId)) {
            // The same answer as for an account that does not exist.
            throw noSuchPerson();
        }
        return ProfileView.of(person, contact);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ProfileView change(long userId, ProfileForm form) {
        User user = lock(userId);
        user.changeProfile(form.displayName(), form.about(), form.profileLinks());
        return announce(user);
    }

    @Transactional(readOnly = true)
    public Optional<byte[]> photo(long viewerId, long personId) {
        if (blocks.hasBlocked(viewerId, personId) || blocks.hasBlocked(personId, viewerId)) {
            return Optional.empty();
        }
        return photos.findById(personId).map(ProfilePhoto::getImage);
    }

    /** Counts against the limit even if the picture turns out to be unusable, because checking it takes work too. */
    public void countPhotoChange(long userId) {
        if (!photoChanges.tryUse(userId)) {
            throw ApiException.tooMany("You've changed your photo a lot. Try again in an hour.");
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ProfileView changePhoto(long userId, byte[] image) {
        User user = lock(userId);
        photos.save(new ProfilePhoto(userId, image));
        user.photoAdded();
        return announce(user);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ProfileView removePhoto(long userId) {
        User user = lock(userId);
        photos.deleteById(userId);
        user.photoRemoved();
        return announce(user);
    }

    /** Shows the change to the person's own pages and to everyone they share a chat with. */
    private ProfileView announce(User user) {
        List<String> audience = new ArrayList<>(members.findChatPartnersOf(user.getId()));
        audience.add(user.getUsername());
        events.send(audience, new ChatEvent(ChatEvent.Type.PROFILE,
                new ChatEvent.Profile(user.getId(), user.getDisplayName(), user.getPhotoVersion())));
        return ProfileView.of(user, null);
    }

    /** Changes to one profile wait for each other, so links never mix and every photo gets its own version. */
    private User lock(long userId) {
        return users.findLockedById(userId).orElseThrow(ProfileService::noSuchPerson);
    }

    private static ApiException noSuchPerson() {
        return ApiException.notFound("That account no longer exists.");
    }
}
