-- How far each user has read into admin_message: anything with a higher id than their row is "unread"
-- for the website bell. No row yet = everything is unread.
ALTER TABLE app_user ADD COLUMN last_notification_seen BIGINT NOT NULL DEFAULT 0;

-- One push-capable device per row. A user can have several (phone + tablet); re-registering the same
-- token just refreshes updated_at, so a stale token eventually ages out instead of growing forever.
CREATE TABLE device_token (
    token      VARCHAR(255) NOT NULL,
    user_uid   VARCHAR(128) NOT NULL,
    updated_at BIGINT       NOT NULL,
    PRIMARY KEY (token)
);
CREATE INDEX idx_device_token_user ON device_token (user_uid);
