-- One row per (path, day): a hit on that page that day increments count. Kept this coarse on purpose —
-- enough for the admin Dashboard's page-view chart, without storing a row per visit forever.
CREATE TABLE page_view (
    path VARCHAR(255) NOT NULL,
    day DATE NOT NULL,
    views INT NOT NULL DEFAULT 0,
    PRIMARY KEY (path, day)
);
