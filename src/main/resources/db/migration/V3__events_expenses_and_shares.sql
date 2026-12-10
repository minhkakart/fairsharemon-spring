-- The rest of the ledger: events, expenses, the share each member bears, and expense tags.
-- The rules the database can hold on its own are written here, so no code path can skip them:
-- an amount is never negative, an event never ends before it starts, and a member has at most one
-- share per expense.

CREATE TABLE events (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    uuid        VARCHAR(64)     NOT NULL,
    user_id     BIGINT UNSIGNED NOT NULL,
    name        VARCHAR(200)    NOT NULL,
    description VARCHAR(1000)   NULL,
    start_date  DATETIME(6)     NOT NULL,
    end_date    DATETIME(6)     NOT NULL,
    is_closed   TINYINT(1)      NOT NULL DEFAULT 0,
    closed_at   DATETIME(6)     NULL,
    created_at  DATETIME(6)     NOT NULL,
    updated_at  DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY ux_events_uuid (uuid),
    KEY ix_events_user_start (user_id, start_date),
    CONSTRAINT ck_events_date_range CHECK (end_date >= start_date),
    CONSTRAINT fk_events_users FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE expenses (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    uuid            VARCHAR(64)     NOT NULL,
    user_id         BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(200)    NOT NULL,
    description     VARCHAR(1000)   NULL,
    expense_time    DATETIME(6)     NOT NULL,
    payer_member_id BIGINT UNSIGNED NOT NULL,
    category_id     BIGINT UNSIGNED NOT NULL,
    event_id        BIGINT UNSIGNED NULL,
    is_settled      TINYINT(1)      NOT NULL DEFAULT 0,
    settled_at      DATETIME(6)     NULL,
    created_at      DATETIME(6)     NOT NULL,
    updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY ux_expenses_uuid (uuid),
    KEY ix_expenses_user_time (user_id, expense_time),
    KEY ix_expenses_payer (payer_member_id),
    KEY ix_expenses_category (category_id),
    KEY ix_expenses_event (event_id),
    CONSTRAINT fk_expenses_users FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    -- RESTRICT: a member or category with expenses is soft-deleted, never removed.
    CONSTRAINT fk_expenses_payer FOREIGN KEY (payer_member_id) REFERENCES members (id) ON DELETE RESTRICT,
    CONSTRAINT fk_expenses_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT,
    CONSTRAINT fk_expenses_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE shares (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    uuid       VARCHAR(64)     NOT NULL,
    expense_id BIGINT UNSIGNED NOT NULL,
    member_id  BIGINT UNSIGNED NOT NULL,
    amount     DECIMAL(18, 2)  NOT NULL,
    note       VARCHAR(500)    NULL,
    created_at DATETIME(6)     NOT NULL,
    updated_at DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY ux_shares_uuid (uuid),
    UNIQUE KEY ux_shares_expense_member (expense_id, member_id),
    KEY ix_shares_member (member_id),
    CONSTRAINT ck_shares_amount_non_negative CHECK (amount >= 0),
    CONSTRAINT fk_shares_expenses FOREIGN KEY (expense_id) REFERENCES expenses (id) ON DELETE CASCADE,
    CONSTRAINT fk_shares_members FOREIGN KEY (member_id) REFERENCES members (id) ON DELETE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE expense_tags (
    expense_id BIGINT UNSIGNED NOT NULL,
    tag_id     BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (expense_id, tag_id),
    KEY ix_expense_tags_tag (tag_id),
    CONSTRAINT fk_expense_tags_expenses FOREIGN KEY (expense_id) REFERENCES expenses (id) ON DELETE CASCADE,
    CONSTRAINT fk_expense_tags_tags FOREIGN KEY (tag_id) REFERENCES tags (id) ON DELETE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
