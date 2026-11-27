-- Separate from last_notification_seen (which only drives the unread dot): this tracks the explicit
-- "Clear all" action in the bell, so cleared messages disappear from that user's bell list entirely,
-- while staying intact in admin_message for the admin's Notification Logs page.
ALTER TABLE app_user ADD COLUMN last_notification_cleared BIGINT NOT NULL DEFAULT 0;
