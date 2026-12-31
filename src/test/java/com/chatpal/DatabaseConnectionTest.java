package com.chatpal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class DatabaseConnectionTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void startsAgainstTheMySqlTestDatabase() {
        assertThat(jdbc.queryForObject("select database()", String.class)).isEqualTo("chatpal_test");
        assertThat(jdbc.queryForObject("select version()", String.class)).startsWith("9.7.");
        assertThat(jdbc.queryForObject("select @@character_set_database", String.class)).isEqualTo("utf8mb4");
    }
}
