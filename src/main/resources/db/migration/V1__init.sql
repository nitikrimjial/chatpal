-- Runs on MySQL 9.7 (local) and TiDB (live). The collation is written out because
-- the two have different defaults; this one ignores case and accents in searches.
-- CHECK constraints are avoided: TiDB does not enforce them by default.
-- All times are UTC.

CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    username      VARCHAR(30)  NOT NULL,
    display_name  VARCHAR(60)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    last_seen_at  DATETIME(6)  NULL,
    created_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_username (username)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE conversations (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    type        VARCHAR(10)  NOT NULL,
    name        VARCHAR(100) NULL,
    -- "lowerUserId:higherUserId" for private chats, so a pair can only have one. NULL for groups.
    private_key VARCHAR(41)  NULL,
    -- Number of the newest message. Unread count = last_seq - the member's last_read_seq.
    last_seq    BIGINT       NOT NULL DEFAULT 0,
    created_by  BIGINT       NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_conversations_private_key (private_key),
    KEY ix_conversations_created_by (created_by),
    CONSTRAINT fk_conversations_created_by FOREIGN KEY (created_by) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE conversation_members (
    conversation_id BIGINT      NOT NULL,
    user_id         BIGINT      NOT NULL,
    role            VARCHAR(10) NOT NULL,
    last_read_seq   BIGINT      NOT NULL DEFAULT 0,
    joined_at       DATETIME(6) NOT NULL,
    PRIMARY KEY (conversation_id, user_id),
    KEY ix_conversation_members_user (user_id),
    CONSTRAINT fk_members_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id),
    CONSTRAINT fk_members_user FOREIGN KEY (user_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE messages (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT        NOT NULL,
    -- 1, 2, 3... within each conversation. Messages are ordered by this, not by id or time.
    seq             BIGINT        NOT NULL,
    sender_id       BIGINT        NOT NULL,
    content         VARCHAR(2000) NOT NULL,
    sent_at         DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_messages_conversation_seq (conversation_id, seq),
    KEY ix_messages_sender (sender_id),
    CONSTRAINT fk_messages_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id),
    CONSTRAINT fk_messages_sender FOREIGN KEY (sender_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
