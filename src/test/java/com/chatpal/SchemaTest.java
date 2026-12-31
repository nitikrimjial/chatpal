package com.chatpal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Rules the database itself must enforce, whatever the Java code does. */
@SpringBootTest
@Transactional
class SchemaTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void rejectsTwoUsersWithTheSameUsername() {
        insertUser("asha");

        assertThatThrownBy(() -> insertUser("asha")).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void rejectsASecondPrivateChatForTheSamePair() {
        long asha = insertUser("asha");
        insertConversation("PRIVATE", "1:2", asha);

        assertThatThrownBy(() -> insertConversation("PRIVATE", "1:2", asha))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void allowsManyGroupsBecauseTheyHaveNoPrivateKey() {
        long asha = insertUser("asha");

        long first = insertConversation("GROUP", null, asha);
        long second = insertConversation("GROUP", null, asha);

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void rejectsAddingTheSameMemberTwice() {
        long asha = insertUser("asha");
        long chat = insertConversation("GROUP", null, asha);
        insertMember(chat, asha);

        assertThatThrownBy(() -> insertMember(chat, asha)).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void rejectsTwoMessagesWithTheSameNumberInOneChat() {
        long asha = insertUser("asha");
        long chat = insertConversation("GROUP", null, asha);
        insertMessage(chat, 1, asha, "first");

        assertThatThrownBy(() -> insertMessage(chat, 1, asha, "second"))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void rejectsAMessageFromAUserWhoDoesNotExist() {
        long asha = insertUser("asha");
        long chat = insertConversation("GROUP", null, asha);

        assertThatThrownBy(() -> insertMessage(chat, 1, -1, "hello"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void storesEmojiAndNonLatinText() {
        long asha = insertUser("asha");
        long chat = insertConversation("GROUP", null, asha);
        insertMessage(chat, 1, asha, "नमस्ते 👋🏽");

        assertThat(jdbc.queryForObject("select content from messages where conversation_id = ?", String.class, chat))
                .isEqualTo("नमस्ते 👋🏽");
    }

    private long insertUser(String username) {
        jdbc.update("insert into users (username, display_name, password_hash, created_at) values (?, ?, 'x', now(6))",
                username, username);
        return lastId();
    }

    private long insertConversation(String type, String privateKey, long createdBy) {
        jdbc.update("insert into conversations (type, private_key, created_by, created_at) values (?, ?, ?, now(6))",
                type, privateKey, createdBy);
        return lastId();
    }

    private void insertMember(long conversationId, long userId) {
        jdbc.update("insert into conversation_members (conversation_id, user_id, role, joined_at) values (?, ?, 'MEMBER', now(6))",
                conversationId, userId);
    }

    private void insertMessage(long conversationId, long seq, long senderId, String content) {
        jdbc.update("insert into messages (conversation_id, seq, sender_id, content, sent_at) values (?, ?, ?, ?, now(6))",
                conversationId, seq, senderId, content);
    }

    private long lastId() {
        return jdbc.queryForObject("select last_insert_id()", Long.class);
    }
}
