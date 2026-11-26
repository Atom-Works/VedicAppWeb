-- One row per signed-in user (uid = the Firebase uid, same on the phone and the website).
-- A row is created the first time that user's token is seen by the API.
CREATE TABLE app_user (
    uid           VARCHAR(128)  NOT NULL,
    email         VARCHAR(255)  NULL,
    created_at    BIGINT        NOT NULL,
    last_seen_at  BIGINT        NOT NULL,
    -- Set by an admin from the dashboard. A blocked user's app/website must refuse to use the account.
    blocked       BOOLEAN       NOT NULL DEFAULT FALSE,
    block_reason  VARCHAR(255)  NULL,
    -- Premium window, set by an admin (manual grant) or by a future payment webhook. NULL = never had premium.
    premium_until BIGINT        NULL,
    PRIMARY KEY (uid)
);
CREATE INDEX idx_app_user_email ON app_user (email);

-- Admin accounts for the dashboard. Separate from app_user on purpose: an admin login must never be
-- reachable by anything a normal signed-in user controls (their Firebase email, display name, etc).
CREATE TABLE admin_user (
    username      VARCHAR(60)   NOT NULL,
    password_hash VARCHAR(255)  NOT NULL,
    PRIMARY KEY (username)
);
