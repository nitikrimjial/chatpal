-- Google's permanent number for the person. Their email address may change, this does not.
ALTER TABLE users ADD COLUMN google_id VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NULL;
ALTER TABLE users ADD UNIQUE KEY uk_users_google_id (google_id);

-- People who signed up with Google have no password, unless they set one later.
ALTER TABLE users MODIFY COLUMN password_hash VARCHAR(100) NULL;
