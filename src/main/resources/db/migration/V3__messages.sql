-- One row per message an admin sent from the dashboard (announcement, subscription reminder, etc.).
CREATE TABLE admin_message (
    id           BIGINT AUTO_INCREMENT NOT NULL,
    subject      VARCHAR(200)  NOT NULL,
    body         TEXT          NOT NULL,
    target       VARCHAR(20)   NOT NULL,   -- ALL | PREMIUM | FREE | ONE
    target_uid   VARCHAR(128)  NULL,       -- set only when target = ONE
    sent_count   INT           NOT NULL,
    failed_count INT           NOT NULL,
    sent_at      BIGINT        NOT NULL,
    PRIMARY KEY (id)
);
