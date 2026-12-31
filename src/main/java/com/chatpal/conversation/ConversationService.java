package com.chatpal.conversation;

import com.chatpal.common.ApiException;
import com.chatpal.message.Message;
import com.chatpal.message.MessageRepository;
import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Private chats and groups. Every method checks that the user belongs to the conversation.
 *
 * <p>Changes to a group first lock its row, so they happen one after another. They read committed data because, at
 * the default level, TiDB would go on to show the members as they were before the wait for the lock.
 */
@Service
public class ConversationService {

    private final ConversationRepository conversations;
    private final ConversationMemberRepository members;
    private final MessageRepository messages;
    private final UserRepository users;
    private final TransactionTemplate transaction;

    public ConversationService(ConversationRepository conversations, ConversationMemberRepository members,
            MessageRepository messages, UserRepository users, TransactionTemplate transaction) {
        this.conversations = conversations;
        this.members = members;
        this.messages = messages;
        this.users = users;
        this.transaction = transaction;
    }

    /** The user's conversations, the most recently active first. */
    @Transactional(readOnly = true)
    public List<ConversationView> list(long userId) {
        List<Conversation> listed = conversations.findListedFor(userId);
        if (listed.isEmpty()) {
            return List.of();
        }
        List<Long> ids = listed.stream().map(Conversation::getId).toList();
        Map<Long, List<ConversationMember>> membersById = members.findAllIn(ids).stream()
                .collect(Collectors.groupingBy(member -> member.getId().conversationId()));
        Map<Long, Message> newestById = messages.findNewestIn(ids).stream()
                .collect(Collectors.toMap(message -> message.getConversation().getId(), Function.identity()));

        Comparator<Conversation> byActivity = Comparator.comparing(conversation -> lastActivity(conversation, newestById));
        return listed.stream()
                .sorted(byActivity.reversed())
                .map(conversation -> ConversationView.of(conversation, membersById.get(conversation.getId()),
                        newestById.get(conversation.getId()), userId))
                .toList();
    }

    /** Finds the chat between two people, or starts it. */
    public ConversationView openPrivateChat(long userId, long otherId) {
        if (userId == otherId) {
            throw ApiException.badRequest("Choose someone other than yourself.");
        }
        String key = Conversation.privateKeyFor(userId, otherId);
        Conversation chat = conversations.findByPrivateKey(key).orElseGet(() -> {
            try {
                return transaction.execute(status -> createPrivateChat(userId, otherId));
            } catch (DataIntegrityViolationException e) {
                // The other person started it between the check and the save.
                return conversations.findByPrivateKey(key).orElseThrow(() -> e);
            }
        });
        return view(chat, userId);
    }

    private Conversation createPrivateChat(long userId, long otherId) {
        User creator = existingUser(userId);
        User other = existingUser(otherId);
        Conversation chat = conversations.save(Conversation.privateChat(creator, other));
        members.save(new ConversationMember(chat, creator, MemberRole.MEMBER));
        members.save(new ConversationMember(chat, other, MemberRole.MEMBER));
        return chat;
    }

    @Transactional
    public ConversationView createGroup(long creatorId, String name, Collection<Long> memberIds) {
        Set<Long> otherIds = new HashSet<>(memberIds);
        otherIds.remove(creatorId);
        if (otherIds.isEmpty()) {
            throw ApiException.badRequest("Choose at least one other person.");
        }
        requireRoomFor(1 + otherIds.size());
        User creator = existingUser(creatorId);
        List<User> others = existingUsers(otherIds);

        Conversation group = conversations.save(Conversation.group(name, creator));
        members.save(new ConversationMember(group, creator, MemberRole.ADMIN));
        for (User other : others) {
            members.save(new ConversationMember(group, other, MemberRole.MEMBER));
        }
        return view(group, creatorId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ConversationView renameGroup(long groupId, long userId, String name) {
        ConversationMember member = lockGroup(groupId, userId);
        requireAdmin(member);
        Conversation group = member.getConversation();
        group.rename(name);
        return view(group, userId);
    }

    /** People who are already in the group are skipped. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ConversationView addMembers(long groupId, long userId, Collection<Long> newIds) {
        ConversationMember admin = lockGroup(groupId, userId);
        requireAdmin(admin);
        Conversation group = admin.getConversation();
        List<ConversationMember> current = members.findAllIn(List.of(groupId));
        Set<Long> addedIds = new HashSet<>(newIds);
        current.forEach(member -> addedIds.remove(member.getUser().getId()));
        requireRoomFor(current.size() + addedIds.size());

        for (User user : existingUsers(addedIds)) {
            ConversationMember added = new ConversationMember(group, user, MemberRole.MEMBER);
            // Earlier messages can be read, but do not count as unread.
            added.markReadUpTo(group.getLastSeq());
            members.save(added);
        }
        return view(group, userId);
    }

    /** Removes someone, or lets the user leave when both ids are theirs. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void removeMember(long groupId, long userId, long removedId) {
        ConversationMember member = lockGroup(groupId, userId);
        if (removedId != userId) {
            requireAdmin(member);
            members.findById(new MemberId(groupId, removedId)).ifPresent(members::delete);
            return;
        }
        members.delete(member);
        if (member.getRole() == MemberRole.ADMIN) {
            members.findAllIn(List.of(groupId)).stream().findFirst().ifPresent(ConversationMember::makeAdmin);
        }
    }

    /** Outsiders get the same answer as for a conversation that does not exist. */
    @Transactional(readOnly = true)
    public void requireMember(long conversationId, long userId) {
        if (!members.existsById(new MemberId(conversationId, userId))) {
            throw conversationNotFound();
        }
    }

    /** Must come before any other read in the transaction. Returns the user's own membership. */
    private ConversationMember lockGroup(long groupId, long userId) {
        Conversation conversation = conversations.findLockedById(groupId).orElseThrow(ConversationService::conversationNotFound);
        ConversationMember member = members.findById(new MemberId(groupId, userId))
                .orElseThrow(ConversationService::conversationNotFound);
        if (conversation.getType() != ConversationType.GROUP) {
            throw ApiException.badRequest("Only groups can be changed.");
        }
        return member;
    }

    private static void requireAdmin(ConversationMember member) {
        if (member.getRole() != MemberRole.ADMIN) {
            throw ApiException.forbidden("Only the group's admin can do this.");
        }
    }

    private static void requireRoomFor(int size) {
        if (size > Conversation.MAX_MEMBERS) {
            throw ApiException.conflict("A group can have at most " + Conversation.MAX_MEMBERS + " people.");
        }
    }

    private User existingUser(long id) {
        return existingUsers(Set.of(id)).getFirst();
    }

    private List<User> existingUsers(Set<Long> ids) {
        List<User> found = users.findAllById(ids);
        if (found.size() < ids.size()) {
            throw ApiException.notFound("That account no longer exists.");
        }
        return found;
    }

    private ConversationView view(Conversation conversation, long viewerId) {
        List<Long> id = List.of(conversation.getId());
        Message newest = messages.findNewestIn(id).stream().findFirst().orElse(null);
        return ConversationView.of(conversation, members.findAllIn(id), newest, viewerId);
    }

    private static Instant lastActivity(Conversation conversation, Map<Long, Message> newestById) {
        Message newest = newestById.get(conversation.getId());
        return newest == null ? conversation.getCreatedAt() : newest.getSentAt();
    }

    private static ApiException conversationNotFound() {
        return ApiException.notFound("This conversation does not exist, or you are not in it.");
    }
}
