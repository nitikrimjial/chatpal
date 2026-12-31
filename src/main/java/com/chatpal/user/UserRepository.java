package com.chatpal.user;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface UserRepository extends JpaRepository<User, Long> {

    /** Ignores case, because the column's collation does. */
    Optional<User> findByUsername(String username);

    /** Also ignores case. Symbols such as "_" only match themselves. */
    List<User> findByUsernameStartingWithAndIdNotOrderByUsername(String start, long excludedId, Limit limit);

    /**
     * Locks people before they are put in a conversation. TiDB locks them anyway when the rows that point to them are
     * saved. Taking the locks in one order first keeps two requests from each waiting for the other.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<User> findLockedByIdInOrderById(Collection<Long> ids);
}
