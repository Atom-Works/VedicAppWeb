-- One row per APK download, capturing the version at the time (app_release only ever holds
-- the current one, so this is the only place download history by version survives an upload).
CREATE TABLE download_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_uid VARCHAR(128) NOT NULL,
    version_name VARCHAR(50) NOT NULL,
    version_code INT NOT NULL,
    ip_address VARCHAR(64),
    downloaded_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_download_log_version ON download_log (version_name);
CREATE INDEX idx_download_log_downloaded_at ON download_log (downloaded_at);
