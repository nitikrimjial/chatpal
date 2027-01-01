-- Addresses are stored in lowercase and compared exactly, so that no similar-looking spelling can stand in for
-- someone else's. Accounts from before this change have none until their owner adds one.
ALTER TABLE users ADD COLUMN email VARCHAR(254) CHARACTER SET ascii COLLATE ascii_bin NULL;
ALTER TABLE users ADD UNIQUE KEY uk_users_email (email);

-- Every login token carries this number. Raising it ends all logins made before.
ALTER TABLE users ADD COLUMN login_version INT NOT NULL DEFAULT 0;

-- Codes sent by email that have not been used yet. Rows are removed after use, or after an hour.
CREATE TABLE email_codes (
    -- Random, and only known to the browser that asked for the code.
    id            VARCHAR(43)  CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    purpose       VARCHAR(10)  NOT NULL,
    email         VARCHAR(254) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    -- Who is adding this address. NULL for the other purposes.
    user_id       BIGINT       NULL,
    -- The account to create once the address is confirmed. NULL for the other purposes.
    username      VARCHAR(30)  NULL,
    display_name  VARCHAR(60)  NULL,
    password_hash VARCHAR(100) NULL,
    code_hash     VARCHAR(43)  CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    tries         INT          NOT NULL DEFAULT 0,
    sent_at       DATETIME(6)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY ix_email_codes_created (created_at),
    KEY ix_email_codes_user (user_id),
    CONSTRAINT fk_email_codes_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
