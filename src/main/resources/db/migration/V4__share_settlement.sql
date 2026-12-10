-- Each share can be marked as paid back on its own, not only the whole expense. V3 has already run
-- everywhere, so the columns come in a new script instead of an edit to V3.

ALTER TABLE shares
    ADD COLUMN is_settled TINYINT(1)  NOT NULL DEFAULT 0 AFTER note,
    ADD COLUMN settled_at DATETIME(6) NULL AFTER is_settled;
