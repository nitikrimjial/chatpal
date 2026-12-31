package com.chatpal.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    /** Ignores case, because the column's collation does. */
    Optional<User> findByUsername(String username);

    /** Also ignores case. Symbols such as "_" only match themselves. */
    List<User> findByUsernameStartingWithAndIdNotOrderByUsername(String start, long excludedId, Limit limit);
}
