-- The demo user and its owner-representative member. Every request acts as this user until Part 4
-- adds a login. Only the dev and test profiles add db/demo to spring.flyway.locations, so this never
-- runs in production.
--
-- A repeatable migration (R__): Flyway runs it after the versioned ones, and again whenever its
-- checksum changes. So it must be safe to run more than once.

INSERT IGNORE INTO users (uuid, username, password_hash, created_at)
VALUES ('019b0000-0000-7000-8000-000000000001', 'demo', '!', UTC_TIMESTAMP(6));

INSERT IGNORE INTO members (uuid, user_id, name, is_owner_representative, created_at)
SELECT '019b0000-0000-7000-8000-000000000002', id, 'Demo', 1, UTC_TIMESTAMP(6)
FROM users
WHERE username = 'demo';
