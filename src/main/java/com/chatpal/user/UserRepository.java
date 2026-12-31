package com.chatpal.user;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    /** Ignores case, because the column's collation does. */
    Optional<User> findByUsername(String username);
}
