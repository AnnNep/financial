--liquibase formatted sql

--changeset notification-seen:1
ALTER TABLE notifications ADD COLUMN seen BOOLEAN NOT NULL DEFAULT FALSE;

--changeset notification-seen:2
CREATE INDEX idx_notifications_user_seen ON notifications (user_id, seen);
