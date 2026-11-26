-- One counter per user. A writer locks this row, so a user's change numbers are handed out one at a time.
CREATE TABLE sync_cursor (
    user_uid VARCHAR(128) NOT NULL,
    last_seq BIGINT       NOT NULL,
    PRIMARY KEY (user_uid)
);

-- Every piece of a user's own data, one row per item. Deleted items stay as rows with deleted = TRUE,
-- so that other devices learn about the delete.
CREATE TABLE sync_record (
    user_uid          VARCHAR(128) NOT NULL,
    collection        VARCHAR(40)  NOT NULL,
    record_id         VARCHAR(100) NOT NULL,
    payload           MEDIUMTEXT   NULL,
    deleted           BOOLEAN      NOT NULL,
    client_updated_at BIGINT       NOT NULL,
    seq               BIGINT       NOT NULL,
    PRIMARY KEY (user_uid, collection, record_id),
    UNIQUE (user_uid, seq)
);
