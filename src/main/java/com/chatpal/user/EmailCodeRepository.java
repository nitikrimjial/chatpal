package com.chatpal.user;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Tries and use are counted by the database in one step, so codes sent in at the same instant cannot slip past. */
@Transactional
interface EmailCodeRepository extends JpaRepository<EmailCode, String> {

    /** Returns 0 if there are no tries left. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update EmailCode c set c.tries = c.tries + 1 where c.id = :id and c.tries < :max")
    int countTry(String id, int max);

    /** Returns 0 if the code was used already. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from EmailCode c where c.id = :id")
    int remove(String id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from EmailCode c where c.createdAt < :time")
    void removeOlderThan(Instant time);
}
