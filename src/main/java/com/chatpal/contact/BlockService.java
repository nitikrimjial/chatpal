package com.chatpal.contact;

import com.chatpal.common.ApiException;
import com.chatpal.common.ChatEvent;
import com.chatpal.common.LiveEvents;
import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Who has blocked whom. A block works in both directions: neither person can reach the other or see more of them than
 * their name. Groups they already share go on as before, or conversations there would have holes.
 */
@Service
public class BlockService {

    private static final int MAX_BLOCKS = 1000;

    private final BlockRepository blocks;
    private final UserRepository users;
    private final LiveEvents events;

    public BlockService(BlockRepository blocks, UserRepository users, LiveEvents events) {
        this.blocks = blocks;
        this.users = users;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ContactView> list(long blockerId) {
        return blocks.findAllOf(blockerId).stream().map(block -> ContactView.hidden(block.getBlocked(), null)).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void block(long blockerId, long blockedId) {
        if (blockerId == blockedId) {
            throw ApiException.badRequest("You can't block yourself.");
        }
        Map<Long, User> people = users.lockAll(Set.of(blockerId, blockedId));
        if (blocks.existsById(new BlockId(blockerId, blockedId))) {
            return;
        }
        if (blocks.countOf(blockerId) >= MAX_BLOCKS) {
            throw ApiException.conflict("You can block at most " + MAX_BLOCKS + " people.");
        }
        blocks.save(new Block(blockerId, people.get(blockedId)));
        tell(people);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void unblock(long blockerId, long blockedId) {
        BlockId id = new BlockId(blockerId, blockedId);
        if (blocks.existsById(id)) {
            Map<Long, User> people = users.lockAll(Set.of(blockerId, blockedId));
            blocks.deleteById(id);
            tell(people);
        }
    }

    public boolean hasBlocked(long blockerId, long blockedId) {
        return blocks.existsById(new BlockId(blockerId, blockedId));
    }

    /** Everyone who blocked this person or was blocked by them. */
    public Set<Long> hiddenFrom(long userId) {
        return others(blocks.findInvolving(userId), userId);
    }

    /** The blocks among these people. Use {@link #others} to find who is hidden from one of them. */
    public List<BlockId> among(Collection<Long> userIds) {
        return userIds.isEmpty() ? List.of() : blocks.findAmong(userIds);
    }

    public static Set<Long> others(List<BlockId> blocks, long userId) {
        return blocks.stream().filter(block -> block.blockerId() == userId || block.blockedId() == userId)
                .map(block -> block.blockerId() == userId ? block.blockedId() : block.blockerId())
                .collect(Collectors.toSet());
    }

    /** Refuses to bring the user together with anyone they blocked or who blocked them. */
    public void requireNoneBetween(long userId, Collection<Long> otherIds) {
        for (long otherId : otherIds) {
            if (hasBlocked(userId, otherId)) {
                throw ApiException.conflict("You blocked this person. Unblock them first.");
            }
            if (hasBlocked(otherId, userId)) {
                throw ApiException.notFound("That account no longer exists.");
            }
        }
    }

    /** Refuses a private message if either has blocked the other. */
    public void requireMayWrite(long userId, long otherId) {
        if (hasBlocked(userId, otherId)) {
            throw ApiException.forbidden("You blocked this person. Unblock them to send a message.");
        }
        if (hasBlocked(otherId, userId)) {
            throw ApiException.forbidden("You can't message this person.");
        }
    }

    private void tell(Map<Long, User> people) {
        events.send(people.values().stream().map(User::getUsername).toList(), new ChatEvent(ChatEvent.Type.PEOPLE, null));
    }
}
