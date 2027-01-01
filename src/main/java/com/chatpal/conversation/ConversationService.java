package com.chatpal.conversation;

import com.chatpal.common.ApiException;
import com.chatpal.common.ChatEvent;
import com.chatpal.common.LiveEvents;
import com.chatpal.common.Theme;
import com.chatpal.contact.BlockId;
import com.chatpal.contact.BlockService;
import com.chatpal.message.HiddenMessageRepository;
import com.chatpal.message.Message;
import com.chatpal.message.MessageRepository;
import com.chatpal.presence.PresenceService;
import com.chatpal.security.CurrentUser;
import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.LongFunction;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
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
    private final HiddenMessageRepository hiddenMessages;
    private final UserRepository users;
    private final TransactionTemplate transaction;
    private final PresenceService presence;
    private final LiveEvents events;
    private final BlockService blocks;

    public ConversationService(ConversationRepository conversations, ConversationMemberRepository members,
            MessageRepository messages, HiddenMessageRepository hiddenMessages, UserRepository users, TransactionTemplate transaction,
            PresenceService presence, LiveEvents events, BlockService blocks) {
        this.conversations = conversations;
        this.members = members;
        this.messages = messages;
        this.hiddenMessages = hiddenMessages;
        this.users = users;
        this.transaction = transaction;
        this.presence = presence;
        this.events = events;
        this.blocks = blocks;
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

        Set<Long> hidden = blocks.hiddenFrom(userId);
        Set<Long> hiddenNewest = newestById.isEmpty() ? Set.of()
                : hiddenMessages.findHiddenFrom(userId, newestById.values().stream().map(Message::getId).toList());

        Comparator<Conversation> byActivity = Comparator.comparing(conversation -> lastActivity(conversation, newestById));
        return listed.stream()
                .sorted(byActivity.reversed())
                .map(conversation -> {
                    Message newest = newestById.get(conversation.getId());
                    return ConversationView.of(conversation, membersById.get(conversation.getId()), newest, userId,
                            newest != null && hiddenNewest.contains(newest.getId()), presence::isOnline, hidden);
                })
                .toList();
    }

    /** Finds the chat between two people, or starts it. */
    public ConversationView openPrivateChat(long userId, long otherId) {
        if (userId == otherId) {
            throw ApiException.badRequest("Choose someone other than yourself.");
        }
        blocks.requireNoneBetween(userId, List.of(otherId));
        String key = Conversation.privateKeyFor(userId, otherId);
        Conversation chat = conversations.findByPrivateKey(key).orElseGet(() -> {
            try {
                return transaction.execute(status -> createPrivateChat(userId, otherId));
            } catch (DataIntegrityViolationException e) {
                // The other person started it between the check and the save.
                return conversations.findByPrivateKey(key).orElseThrow(() -> e);
            }
        });
        return views(chat).apply(userId);
    }

    private Conversation createPrivateChat(long userId, long otherId) {
        Map<Long, User> people = users.lockAll(Set.of(userId, otherId));
        Conversation chat = conversations.save(Conversation.privateChat(people.get(userId), people.get(otherId)));
        for (User person : people.values()) {
            members.save(new ConversationMember(chat, person, MemberRole.MEMBER));
        }
        return chat;
    }

    @Transactional
    public ConversationView createGroup(long creatorId, String name, Collection<Long> memberIds) {
        Set<Long> ids = new HashSet<>(memberIds);
        ids.add(creatorId);
        if (ids.size() == 1) {
            throw ApiException.badRequest("Choose at least one other person.");
        }
        requireRoomFor(ids.size());
        blocks.requireNoneBetween(creatorId, memberIds.stream().filter(id -> id != creatorId).toList());
        Map<Long, User> people = users.lockAll(ids);

        Conversation group = conversations.save(Conversation.group(name, people.get(creatorId)));
        people.forEach((id, person) -> members.save(
                new ConversationMember(group, person, id == creatorId ? MemberRole.ADMIN : MemberRole.MEMBER)));
        return announce(group).apply(creatorId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ConversationView renameGroup(long groupId, long userId, String name) {
        ConversationMember member = lockGroup(groupId, userId);
        requireAdmin(member);
        Conversation group = member.getConversation();
        group.rename(name);
        return announce(group).apply(userId);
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
        blocks.requireNoneBetween(userId, addedIds);

        for (User user : users.lockAll(addedIds).values()) {
            ConversationMember added = new ConversationMember(group, user, MemberRole.MEMBER);
            // Earlier messages can be read, but do not count as unread.
            added.markReadUpTo(group.getLastSeq());
            members.save(added);
        }
        return announce(group).apply(userId);
    }

    /** Removes someone, or lets the user leave when both ids are theirs. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void removeMember(long groupId, long userId, long removedId) {
        ConversationMember member = lockGroup(groupId, userId);
        ConversationMember removed = member;
        if (removedId != userId) {
            requireAdmin(member);
            removed = members.findById(new MemberId(groupId, removedId)).orElse(null);
        }
        if (removed == null) {
            return;
        }
        members.delete(removed);
        if (removed.getRole() == MemberRole.ADMIN) {
            members.findAllIn(List.of(groupId)).stream().findFirst().ifPresent(ConversationMember::makeAdmin);
        }
        events.send(List.of(removed.getUser().getUsername()), new ChatEvent(ChatEvent.Type.CONVERSATION_REMOVED,
                new ChatEvent.ConversationRemoved(groupId)));
        announce(member.getConversation());
    }

    /** Only changes the user's own list. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setArchived(long conversationId, long userId, boolean archived) {
        ConversationMember member = requireMember(conversationId, userId);
        member.setArchived(archived);
        announceToOwnPages(member);
    }

    /** Only changes how the user sees the conversation. Null makes it look like the rest of the app again. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setTheme(long conversationId, long userId, Theme theme) {
        ConversationMember member = requireMember(conversationId, userId);
        member.setTheme(theme);
        announceToOwnPages(member);
    }

    private void announceToOwnPages(ConversationMember member) {
        events.send(List.of(member.getUser().getUsername()), new ChatEvent(ChatEvent.Type.CONVERSATION,
                views(member.getConversation()).apply(member.getUser().getId())));
    }

    /** Deletes a private chat on the user's side. What both people have deleted is removed for good. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void clear(long conversationId, long userId) {
        ConversationMember member = lock(conversationId, userId);
        if (member.getConversation().getType() == ConversationType.GROUP) {
            throw ApiException.badRequest("Leave the group instead.");
        }
        member.clear();
        long clearedByAll = members.findAllIn(List.of(conversationId)).stream()
                .mapToLong(ConversationMember::getClearedSeq).min().orElse(0);
        if (clearedByAll > 0) {
            messages.deleteUpTo(conversationId, clearedByAll);
        }
        events.send(List.of(member.getUser().getUsername()), new ChatEvent(ChatEvent.Type.CONVERSATION_REMOVED,
                new ChatEvent.ConversationRemoved(conversationId)));
    }

    /** Remembers how far someone has read and shows it to the members. Ignores anyone who is not one of them. */
    @Transactional
    public void markRead(long conversationId, long userId, long seq) {
        long newest = conversations.findById(conversationId).map(Conversation::getLastSeq).orElse(0L);
        long lastRead = Math.min(seq, newest);
        if (members.moveReadPosition(conversationId, userId, lastRead) > 0) {
            events.send(members.findAudienceOf(userId, conversationId), new ChatEvent(ChatEvent.Type.READ,
                    new ChatEvent.Read(conversationId, userId, lastRead)));
        }
    }

    /** Tells the other members that someone is typing. Ignores anyone who is not one of them. */
    public void showTyping(long conversationId, CurrentUser user) {
        List<String> others = new ArrayList<>(members.findAudienceOf(user.id(), conversationId));
        if (others.remove(user.username())) {
            events.send(others, new ChatEvent(ChatEvent.Type.TYPING, new ChatEvent.Typing(conversationId, user.id())));
        }
    }

    /** Outsiders get the same answer as for a conversation that does not exist. */
    @Transactional(readOnly = true)
    public ConversationMember requireMember(long conversationId, long userId) {
        return members.findById(new MemberId(conversationId, userId)).orElseThrow(ConversationService::conversationNotFound);
    }

    /**
     * Makes other changes to the conversation wait until this transaction ends. Must come before any other read in it.
     * Returns the user's own membership.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ConversationMember lock(long conversationId, long userId) {
        conversations.findLockedById(conversationId).orElseThrow(ConversationService::conversationNotFound);
        return members.findById(new MemberId(conversationId, userId)).orElseThrow(ConversationService::conversationNotFound);
    }

    private ConversationMember lockGroup(long groupId, long userId) {
        ConversationMember member = lock(groupId, userId);
        if (member.getConversation().getType() != ConversationType.GROUP) {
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

    /** Sends the conversation to its members, each seeing it their own way. */
    private LongFunction<ConversationView> announce(Conversation conversation) {
        LongFunction<ConversationView> views = views(conversation);
        // The member list is the same in every view, so any id will do to read it.
        for (ConversationView.Member member : views.apply(0).members()) {
            events.send(List.of(member.username()), new ChatEvent(ChatEvent.Type.CONVERSATION, views.apply(member.userId())));
        }
        return views;
    }

    /** The conversation as seen by the member with a given id. */
    private LongFunction<ConversationView> views(Conversation conversation) {
        List<Long> id = List.of(conversation.getId());
        List<ConversationMember> everyone = members.findAllIn(id);
        Message newest = messages.findNewestIn(id).stream().findFirst().orElse(null);
        Set<Long> whoHidNewest = newest == null ? Set.of() : hiddenMessages.findWhoHid(newest.getId());
        List<BlockId> among = blocks.among(everyone.stream().map(member -> member.getUser().getId()).toList());
        return viewerId -> ConversationView.of(conversation, everyone, newest, viewerId,
                whoHidNewest.contains(viewerId), presence::isOnline, BlockService.others(among, viewerId));
    }

    private static Instant lastActivity(Conversation conversation, Map<Long, Message> newestById) {
        Message newest = newestById.get(conversation.getId());
        return newest == null ? conversation.getCreatedAt() : newest.getSentAt();
    }

    private static ApiException conversationNotFound() {
        return ApiException.notFound("This conversation does not exist, or you are not in it.");
    }
}
