-- Categories and tags are soft-deleted, and a name must be unique among the ACTIVE ones of a ledger:
-- deleting "Food" and creating "Food" again must work.
--
-- PostgreSQL would say CREATE UNIQUE INDEX ... WHERE is_deleted = 0. MariaDB has no partial index.
-- Instead, a generated column holds the name while the row is active and NULL once it is deleted.
-- A unique index allows any number of NULLs, so deleted rows never collide. The column collation is
-- utf8mb4_unicode_ci, so "Food" and "food" count as the same name.

CREATE TABLE categories (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    uuid        VARCHAR(64)     NOT NULL,
    user_id     BIGINT UNSIGNED NOT NULL,
    name        VARCHAR(100)    NOT NULL,
    color       VARCHAR(7)      NOT NULL,
    icon        VARCHAR(50)     NULL,
    is_default  TINYINT(1)      NOT NULL DEFAULT 0,
    is_deleted  TINYINT(1)      NOT NULL DEFAULT 0,
    active_name VARCHAR(100) AS (IF(is_deleted = 0, name, NULL)) PERSISTENT,
    created_at  DATETIME(6)     NOT NULL,
    updated_at  DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY ux_categories_uuid (uuid),
    UNIQUE KEY ux_categories_user_active_name (user_id, active_name),
    CONSTRAINT ck_categories_color CHECK (color REGEXP '^#[0-9A-Fa-f]{6}$'),
    CONSTRAINT fk_categories_users FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE tags (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    uuid        VARCHAR(64)     NOT NULL,
    user_id     BIGINT UNSIGNED NOT NULL,
    name        VARCHAR(100)    NOT NULL,
    is_deleted  TINYINT(1)      NOT NULL DEFAULT 0,
    active_name VARCHAR(100) AS (IF(is_deleted = 0, name, NULL)) PERSISTENT,
    created_at  DATETIME(6)     NOT NULL,
    updated_at  DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY ux_tags_uuid (uuid),
    UNIQUE KEY ux_tags_user_active_name (user_id, active_name),
    CONSTRAINT fk_tags_users FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
