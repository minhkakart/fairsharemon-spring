# Lesson 12: Migrations in plain SQL with Flyway, and why ddl-auto=update never reaches production

Tag: `lesson-12`

Lesson 11 created the tables with a `schema.sql` that ran on every start. That can't change a column that already exists, and nothing records what ran. This lesson replaces it with Flyway, adds the rest of the core schema, and puts the rules the database can hold into the database.

## What's in the tag

| File | What it is |
|---|---|
| `db/migration/V1__users_and_members.sql` | Lesson 11's two tables, unchanged |
| `db/migration/V2__categories_and_tags.sql` | Soft-deletable categories and tags, unique name among active rows |
| `db/migration/V3__events_expenses_and_shares.sql` | Events, expenses, shares, expense tags, with CHECK constraints |
| `db/demo/R__demo_user.sql` | The demo user, for the dev and test profiles only |
| `lesson12/SchemaRulesTest.java` | The constraints, tested with plain SQL |
| `lesson12/MigrationsTest.java` | What Flyway ran, and what happens when an applied script is edited |
| `lesson12/DdlAutoUpdateTest.java` | What `ddl-auto=update` does to a table with data in it |

## Setup

`spring-boot-starter-flyway` plus `org.flywaydb:flyway-mysql` (MariaDB support lives in that module). Boot runs Flyway at startup, before Hibernate: the `entityManagerFactory` bean depends on `flywayInitializer`. Hibernate keeps `ddl-auto=validate`, so it checks the result of the migrations and never changes anything itself.

```yaml
spring:
  flyway:
    locations: classpath:db/migration          # dev and test add classpath:db/demo
  jpa:
    hibernate:
      ddl-auto: validate
```

A versioned script (`V2__...sql`) runs once, in version order, and is recorded with a checksum in `flyway_schema_history`. A repeatable script (`R__...sql`) runs after the versioned ones and again whenever its checksum changes, so it must be safe to run twice; the demo user uses `INSERT IGNORE`.

## The first start: a database that already had tables

My dev database still had Lesson 11's tables, but no history table. Flyway refused to start:

```
Found non-empty schema(s) `fairsharemon_spring` but no schema history table.
Use baseline() or set baselineOnMigrate to true to initialize the schema history table.
```

`V1` is exactly what `schema.sql` created, so I baselined that database once at version 1, from the command line:

```sh
java -jar target/fairsharemon-spring-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev \
     --spring.flyway.baseline-on-migrate=true --spring.flyway.baseline-version=1
```

Flyway recorded `<< Flyway Baseline >>` as version 1 and ran V2, V3 and the demo script. I did not put `baseline-on-migrate` in the config: pointed at the wrong non-empty database, it would mark it as migrated and carry on. The test database I emptied instead, so the tests run every script from V1.

If you ran lesson 11 locally, do the same once.

## Rules the database holds

| Rule | How | Test |
|---|---|---|
| A share is never negative | `CHECK (amount >= 0)` | `aNegativeShareIsRejectedByTheDatabase` |
| An event never ends before it starts | `CHECK (end_date >= start_date)` | `anEventCannotEndBeforeItStarts` |
| A category colour is `#RRGGBB` | `CHECK (color REGEXP ...)` | `aCategoryColourMustBeAHexColour` |
| One share per member per expense | `UNIQUE (expense_id, member_id)` | `aMemberHasAtMostOneSharePerExpense` |
| A tag or category name is unique among the active ones of a ledger | generated column + unique index | five tests below |

MariaDB enforces CHECK constraints (since 10.2). A violation is error 4025, which Spring turns into a `DataIntegrityViolationException`; a duplicate key becomes a `DuplicateKeyException`. Both name the constraint, which is why every constraint here has a name.

`SchemaRulesTest` uses `JdbcTemplate` and plain SQL on purpose: the database must hold these rules even when no Java code checks them.

## Unique among active rows, without a partial index

Tags and categories are soft-deleted. Deleting "Food" and creating "Food" again must work, but two active "Food" tags must not exist.

PostgreSQL would use a partial index:

```sql
CREATE UNIQUE INDEX ux_tags_active_name ON tags (user_id, name) WHERE is_deleted = false;
```

MariaDB has no partial index. A generated column does the same job:

```sql
active_name VARCHAR(100) AS (IF(is_deleted = 0, name, NULL)) PERSISTENT,
UNIQUE KEY ux_tags_user_active_name (user_id, active_name)
```

`active_name` is the name while the row is active and NULL once it is deleted. A unique index allows any number of NULLs, so deleted rows never collide. The table collation is `utf8mb4_unicode_ci`, so "Trip" and "TRIP" count as the same name.

| Test | Result |
|---|---|
| `twoActiveTagsCannotShareAName` | duplicate key |
| `theComparisonIgnoresCase` | duplicate key |
| `aDeletedTagFreesItsName` | allowed |
| `anyNumberOfDeletedTagsCanShareAName` | allowed |
| `restoringADeletedTagFailsIfTheNameIsTakenAgain` | duplicate key on the UPDATE |
| `anotherLedgerCanUseTheSameName` | allowed |

The entities in later lessons don't map `active_name`; `ddl-auto=validate` ignores columns no entity mentions.

## Never edit an applied script

`editingAScriptThatAlreadyRanFailsValidation` runs a script into a scratch history table, changes one word in the file, and calls `validate()`: `Migration checksum mismatch`. At startup that stops the application. A change to the schema is always a new script.

## What ddl-auto=update actually does

I expected `update` to only add missing tables and columns. On Hibernate 7.4 with MariaDB 11.7 it does more. `DdlAutoUpdateTest` starts with a table `text VARCHAR(50) NOT NULL` holding "Rent for December", then starts Hibernate with a changed entity:

| Entity change | What `update` sent | Result |
|---|---|---|
| `length = 100` | `alter table ... modify column text varchar(100) not null` | column widened |
| `length = 10`, strict mode on (the default) | the same ALTER with `varchar(10)` | MariaDB refuses ("Data truncated"); Hibernate logs a **WARN** and **starts anyway**. Entity says 10, column says 50 |
| `length = 10`, strict mode off | the same ALTER | column is `varchar(10)`; the row is now **"Rent for D"**. No error |
| field renamed `text` → `body` | `add column body` | both columns exist; existing rows read an empty `body`; the old `NOT NULL text` column makes every new insert fail |

So `update` is not "safe because it only adds". It alters column types; whether the data survives depends on a server setting; and a failed change is a log line, not a failed start. It also has no history, no order, no review and no way to rename. In a migration, each of these is one reviewed line of SQL:

```sql
ALTER TABLE notes MODIFY COLUMN text VARCHAR(100) NOT NULL;
ALTER TABLE notes RENAME COLUMN text TO body;
```

## Limits

- The tests still run against a local test database. The API tests from earlier lessons leave rows behind. Lesson 13 moves to Testcontainers.
- Flyway runs at application startup. With several instances starting at once, Flyway takes a database lock so only one migrates, but a long migration still delays every start. Running migrations as a separate step comes with Docker in Part 7.
- "Restore a deleted tag when its name is reused" is a business rule, not a constraint: lesson 17.
- At startup the MariaDB driver logs `Unknown system variable 'WSREP_ON'`: Flyway asks whether the server is a Galera cluster, and a single server doesn't know the variable. It is harmless.
