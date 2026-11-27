-- Profile photos live in the database, not in files: the database volume survives every redeploy, while a file
-- written inside the app container is lost on rebuild if the server's compose file has no volume for it.
CREATE TABLE profile_image (
    uid        VARCHAR(128) NOT NULL,
    image      MEDIUMBLOB   NOT NULL,
    updated_at BIGINT       NOT NULL,
    PRIMARY KEY (uid)
);
