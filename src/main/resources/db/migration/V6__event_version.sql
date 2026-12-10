-- @Version on Event: every UPDATE of an event checks the version it read and increments it. Two
-- transactions that read the same version can't both write: the second UPDATE matches no row,
-- and Hibernate reports the conflict instead of silently overwriting the first.

ALTER TABLE events
    ADD COLUMN version BIGINT UNSIGNED NOT NULL DEFAULT 0 AFTER closed_at;
