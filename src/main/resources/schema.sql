-- Run by Spring Boot on every start (spring.sql.init.mode=always), before Hibernate checks the
-- entities against it (spring.jpa.hibernate.ddl-auto=validate). So every statement has to be safe
-- to run twice. Flyway replaces this file in lesson 12.

CREATE TABLE IF NOT EXISTS users (
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    uuid          VARCHAR(64)     NOT NULL,
    username      VARCHAR(32)     NOT NULL,
    password_hash VARCHAR(100)    NOT NULL,
    tier          VARCHAR(16)     NOT NULL DEFAULT 'FREE',
    role          VARCHAR(16)     NOT NULL DEFAULT 'USER',
    status        VARCHAR(16)     NOT NULL DEFAULT 'ACTIVE',
    created_at    DATETIME(6)     NOT NULL,
    updated_at    DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY ux_users_uuid (uuid),
    UNIQUE KEY ux_users_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS members (
    id                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    uuid                    VARCHAR(64)     NOT NULL,
    user_id                 BIGINT UNSIGNED NOT NULL,
    name                    VARCHAR(100)    NOT NULL,
    is_owner_representative TINYINT(1)      NOT NULL DEFAULT 0,
    is_deleted              TINYINT(1)      NOT NULL DEFAULT 0,
    created_at              DATETIME(6)     NOT NULL,
    updated_at              DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY ux_members_uuid (uuid),
    KEY ix_members_user_id (user_id),
    CONSTRAINT fk_members_users FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
