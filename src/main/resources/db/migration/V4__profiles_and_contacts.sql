ALTER TABLE users
    ADD COLUMN about VARCHAR(200) NULL,
    -- Goes up with every new photo, so browsers can keep the ones they have. 0 means no photo.
    ADD COLUMN photo_version INT NOT NULL DEFAULT 0;

CREATE TABLE profile_links (
    user_id BIGINT       NOT NULL,
    place   INT          NOT NULL,
    label   VARCHAR(30)  NOT NULL,
    address VARCHAR(300) NOT NULL,
    PRIMARY KEY (user_id, place),
    CONSTRAINT fk_profile_links_user FOREIGN KEY (user_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Apart from the users, who are loaded with every list of chats.
CREATE TABLE profile_photos (
    user_id BIGINT NOT NULL,
    image   BLOB   NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_profile_photos_user FOREIGN KEY (user_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE contacts (
    owner_id   BIGINT      NOT NULL,
    person_id  BIGINT      NOT NULL,
    -- What the owner calls them. NULL for their own name.
    nickname   VARCHAR(60) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (owner_id, person_id),
    KEY ix_contacts_person (person_id),
    CONSTRAINT fk_contacts_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT fk_contacts_person FOREIGN KEY (person_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE blocks (
    blocker_id BIGINT      NOT NULL,
    blocked_id BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (blocker_id, blocked_id),
    KEY ix_blocks_blocked (blocked_id),
    CONSTRAINT fk_blocks_blocker FOREIGN KEY (blocker_id) REFERENCES users (id),
    CONSTRAINT fk_blocks_blocked FOREIGN KEY (blocked_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
