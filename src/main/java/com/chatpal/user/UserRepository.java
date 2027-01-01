package com.chatpal.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

    /** Ignores case, because the column's collation does. */
    Optional<User> findByUsername(String username);

    /** Expects the address in lowercase, the way it is stored. */
    Optional<User> findByEmail(String email);

    Optional<User> findByGoogleId(String googleId);

    @Query("select u.loginVersion from User u where u.id = :id")
    Optional<Integer> findLoginVersion(long id);

    /** Also ignores case. Symbols such as "_" only match themselves. */
    List<User> findByUsernameStartingWithAndIdNotOrderByUsername(String start, long excludedId, Limit limit);

    /**
     * Makes others who want to lock this user wait until this transaction ends. Written as SQL because Hibernate's own
     * version ends in "for update of" and an alias, which TiDB only understands from version 8.5.6 on.
     */
    @Query(value = "select * from users where id = :id for update", nativeQuery = true)
    Optional<User> findLockedById(Long id);
}
