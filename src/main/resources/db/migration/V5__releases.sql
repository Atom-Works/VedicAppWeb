-- A single current APK release: the admin overwrites it on each upload, the public download page
-- always serves whatever row is here. No history is kept — only ever one row, id = 1.
CREATE TABLE app_release (
    id INT PRIMARY KEY,
    version_name VARCHAR(50) NOT NULL,
    version_code INT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    uploaded_at TIMESTAMP NOT NULL
);
