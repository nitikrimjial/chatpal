-- The names of colour themes, not the colours themselves. NULL means the look everyone starts with.
ALTER TABLE users ADD COLUMN brightness VARCHAR(10) NULL;
ALTER TABLE users ADD COLUMN theme VARCHAR(20) NULL;

-- Only for this member. NULL means the same as the rest of the app.
ALTER TABLE conversation_members ADD COLUMN theme VARCHAR(20) NULL;
