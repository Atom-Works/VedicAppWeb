-- The dashboard's "Clean server junk" button. The website only writes the request here; a fixed script on the
-- server (deploy/server-cleanup.sh) does the cleaning and writes the result back. Times are epoch millis.
CREATE TABLE server_cleanup (
    id INT PRIMARY KEY,
    requested_at BIGINT NOT NULL,
    finished_at BIGINT NOT NULL,
    result VARCHAR(200)
);
INSERT INTO server_cleanup (id, requested_at, finished_at, result) VALUES (1, 0, 0, NULL);
