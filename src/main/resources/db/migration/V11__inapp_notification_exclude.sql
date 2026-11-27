-- The admin's own uid, when an "In-app notification" is sent from the admin's own signed-in account:
-- lets the bell/Android push skip showing the admin their own broadcast, without needing a second table.
ALTER TABLE admin_message ADD COLUMN excluded_uid VARCHAR(128) NULL;
