-- Server-side kill switches for premium features. A missing row means "on" (see FeatureFlagService),
-- so a brand-new feature the app ships with is never accidentally off until an admin turns it off.
CREATE TABLE feature_flag (
    feature_key VARCHAR(60) NOT NULL,
    enabled     BOOLEAN     NOT NULL,
    updated_at  BIGINT      NOT NULL,
    PRIMARY KEY (feature_key)
);
