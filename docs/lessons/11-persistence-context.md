# Lesson 11: Why my entity got updated without calling save()

Tag: `lesson-11`

Part 3 starts here. Members move from an in-memory map to MariaDB, with Spring Data JPA and Hibernate 7. The API contract does not change: same routes, same envelope, same error codes.

## What's in the tag

| File | What it is |
|---|---|
| `member/Member.java` | The first JPA entity: an `IDENTITY` key, a public UUIDv7, the owning user's id |
| `member/MemberRepository.java` | A Spring Data repository with derived queries |
| `member/MemberService.java` | `rename` with `@Transactional` and no `save()` |
| `user/User.java`, `user/UserRepository.java` | The `users` table, ready for Part 4 |
| `user/CurrentUser.java`, `user/DemoCurrentUser.java` | Who is asking; until Part 4 always the demo user |
| `schema.sql`, `data.sql` | The tables and the demo user, run on every start |
| `lesson11/DirtyCheckingTest.java` | What reaches the database, and when |
| `lesson11/EntityBasicsTest.java` | UUIDv7, derived queries, another user's member |

Run everything with `./mvnw test`. The tests need the MariaDB setup described in the README.

## The entity

```java
@Entity
@Table(name = "members")
public class Member {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;                       // internal key, never sent to clients

    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false, length = 64)
    private String uuid;                   // the id clients see
    ...
}
```

Until now `Member` was a record. An entity can't be one: Hibernate needs a no-argument constructor and fields it can set. The class has getters and one method that changes state, `rename`.

Two ids:
- `id` is a `BIGINT AUTO_INCREMENT`. Small, fast to join on, and never in a URL.
- `uuid` is what the API returns. Hibernate 7 generates it as a UUIDv7 (`@UuidGenerator(style = VERSION_7)`). The first 48 bits are the creation time in milliseconds, so new rows go to the end of the unique index instead of a random place in it. `EntityBasicsTest` reads that timestamp back.

With `IDENTITY`, `persist` has to run the INSERT at once to learn the id. That is also when the uuid is generated, so `save()` returns an entity whose uuid is already set.

## The persistence context

Inside a transaction, Hibernate keeps every entity it loads in a persistence context, together with a snapshot of its values. Two consequences:

1. **One row, one object.** Load the same row twice in a transaction and you get the same instance (`oneTransactionHandsOutOneObjectPerRow`).
2. **Dirty checking.** At commit (and before a query that could see the change), Hibernate compares each managed entity with its snapshot and sends an UPDATE for those that differ.

So this is the whole rename:

```java
@Transactional
public Member rename(String uuid, String newName) {
    Member member = get(uuid);
    member.rename(clean(newName));
    return member;
}
```

The SQL it sends, from `spring.jpa.show-sql=true`:

```sql
select m1_0.id, ... from members m1_0 where m1_0.uuid=? and m1_0.user_id=?
update members set is_deleted=?,name=? where id=?
```

The UPDATE sets every column that may change, not only the one that did. Columns marked `updatable = false` (`uuid`, `user_id`, `created_at`, `is_owner_representative`) are left out. `@DynamicUpdate` would limit it to changed columns, at the cost of a different SQL string per combination.

## What `DirtyCheckingTest` shows

Every test commits for real and reads the row back with `JdbcTemplate`. Hibernate statistics count the UPDATEs.

| Test | UPDATEs | Row after |
|---|---|---|
| `theServiceRenamesWithoutCallingSave` | 1 | renamed |
| `insideATransactionAChangedEntityIsWrittenAtCommit` | 1 | renamed |
| `withoutATransactionTheSameCodeLosesTheChange` | 0 | **unchanged** |
| `aDetachedEntityNeedsSaveWhichMergesIt` | 1 | renamed, after an extra SELECT |
| `callingSaveOnAManagedEntityAddsNothing` | 1 | renamed |
| `settingTheSameValueWritesNothing` | 0 | unchanged |

The third row is the trap. Without `@Transactional`, `repository.findByUuidAndUserId(...)` runs in its own short transaction. When it returns, the persistence context is closed and the entity is **detached**. Changing it changes a Java object and nothing else. No error, no warning.

Calling `save()` on a detached entity works, but not the way it looks: Spring Data sees an id and calls `merge()`. Hibernate loads the row again (`select ... where id=?`), copies your values onto that copy, and returns the copy. The object you passed in stays detached.

`save()` on an entity that is already managed is harmless: it returns the same instance and the UPDATE count stays at one.

## Derived queries and the current user

```java
Optional<Member> findByUuidAndUserId(String uuid, Long userId);
List<Member> findByUserIdAndDeletedFalseOrderByOwnerRepresentativeDescNameAsc(Long userId);
```

Spring Data builds the JPQL from the method name. The second name is long, but it says exactly what it does. Lesson 16 moves the dynamic filters to Specifications.

Every lookup includes the user id. `CurrentUser` supplies it, so no controller can pass the wrong one. Until Part 4 the answer is the demo user that `data.sql` inserts. A member of another user's ledger is not found: 404 with code 3000, the same as a uuid that doesn't exist (`aMemberOfAnotherLedgerIsNotFound`).

## The schema, for now

`spring.jpa.hibernate.ddl-auto=validate`: Hibernate never creates or changes a table. At startup it checks that every entity has its table and every field its column, with a compatible type, and refuses to start if not. The tables come from `schema.sql`, which Spring Boot runs on every start (`spring.sql.init.mode=always`) before Hibernate starts, so every statement is `CREATE TABLE IF NOT EXISTS` or `INSERT IGNORE`.

That works for two tables. It can't change a column that already exists, and nothing records what ran. Lesson 12 replaces it with Flyway.

Instants are stored as `DATETIME(6)` in UTC: `hibernate.jdbc.time_zone=UTC` makes the driver write and read them that way whatever the JVM's time zone is (`createdAtSurvivesTheRoundTripAsUtc`).

## Credentials

The datasource URL is in `application.yaml`; the username and password are not in any committed file. Locally they are in `config/application-dev.yaml` and `config/application-test.yaml`, which Spring Boot reads from the working directory and git ignores. In production they come from `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`.

## Limits

- Tests run against a local test database and do not roll back. `lesson11` tests delete what they create; the older API tests leave their members behind. Lesson 13 moves to Testcontainers with a clean database per run.
- `spring.jpa.open-in-view` is still on (Boot logs a warning). During a web request it keeps the persistence context open, so an entity loaded outside a transaction is still managed until the response is written. Lesson 14 turns it off and explains why.
- `Member.userId` is a plain column, not a `@ManyToOne`. Relations come in lesson 14.
