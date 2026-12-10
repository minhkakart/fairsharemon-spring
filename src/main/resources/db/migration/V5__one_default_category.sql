-- Each ledger has exactly one default category: the one an expense gets when none is chosen.
--
-- "At most one" is the database's job. default_user_id holds the user id only on the row that is
-- the default (and not deleted), NULL everywhere else, and a UNIQUE index ignores NULLs: so two
-- defaults for the same user are one duplicate key. The same trick as active_name in V2.
--
-- "At least one" is the service's job: the default can't be deleted, and making another category
-- the default unsets the old one in the same transaction. The CHECK below backs the first rule.

ALTER TABLE categories
    ADD COLUMN default_user_id BIGINT UNSIGNED AS (IF(is_default = 1 AND is_deleted = 0, user_id, NULL)) PERSISTENT,
    ADD UNIQUE KEY ux_categories_one_default (default_user_id),
    ADD CONSTRAINT ck_categories_default_not_deleted CHECK (NOT (is_default = 1 AND is_deleted = 1));
