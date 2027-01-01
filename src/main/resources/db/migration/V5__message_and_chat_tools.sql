-- A deleted message keeps its row, without its text, because unread counts depend on unbroken numbers.
ALTER TABLE messages ADD COLUMN edited_at DATETIME(6) NULL;
ALTER TABLE messages ADD COLUMN deleted_at DATETIME(6) NULL;

-- Both only change what this member sees. NULL: not archived, and never deleted the chat.
ALTER TABLE conversation_members ADD COLUMN archived_at DATETIME(6) NULL;
ALTER TABLE conversation_members ADD COLUMN cleared_seq BIGINT NULL;

-- Messages that someone deleted only for themselves.
CREATE TABLE hidden_messages (
    user_id    BIGINT NOT NULL,
    message_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, message_id),
    KEY ix_hidden_messages_message (message_id),
    CONSTRAINT fk_hidden_messages_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_hidden_messages_message FOREIGN KEY (message_id) REFERENCES messages (id) ON DELETE CASCADE
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
