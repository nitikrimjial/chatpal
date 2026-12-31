package com.chatpal.user;

import jakarta.persistence.LockModeType;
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

    /** Makes others who want to lock this user wait until this transaction ends. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findLockedById(Long id);
}
