package com.chatpal.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.TimeZoneExtension;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@ExtendWith(TimeZoneExtension.class)
class UserRepositoryTest {

    @Autowired
    private UserRepository users;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void storesUsernamesInLowercase() {
        User asha = users.saveAndFlush(new User("AshaK", "Asha K", "hash"));

        assertThat(jdbc.queryForObject("select username from users where id = ?", String.class, asha.getId()))
                .isEqualTo("ashak");
    }

    @Test
    void findsAUserWhateverCaseIsTyped() {
        users.saveAndFlush(new User("asha", "Asha K", "hash"));

        assertThat(users.findByUsername("ASHA")).get().extracting(User::getDisplayName).isEqualTo("Asha K");
        assertThat(users.findByUsername("ravi")).isEmpty();
    }

    @Test
    void storesTimesInUtc() {
        User asha = new User("asha", "Asha K", "hash");
        asha.setLastSeenAt(Instant.parse("2026-01-02T20:30:00.123456Z"));
        users.saveAndFlush(asha);

        assertThat(jdbc.queryForObject("select cast(last_seen_at as char) from users where id = ?", String.class, asha.getId()))
                .isEqualTo("2026-01-02 20:30:00.123456");

        entityManager.clear();
        assertThat(users.findById(asha.getId())).get().extracting(User::getLastSeenAt)
                .isEqualTo(Instant.parse("2026-01-02T20:30:00.123456Z"));
    }

    @Test
    void recordsWhenTheAccountWasCreated() {
        Instant before = Instant.now().minusSeconds(1);
        User asha = users.saveAndFlush(new User("asha", "Asha K", "hash"));
        entityManager.clear();

        assertThat(users.findById(asha.getId()).orElseThrow().getCreatedAt())
                .isBetween(before, Instant.now().plusSeconds(1));
    }
}
