# Lesson 13: Integration tests against a real MariaDB with Testcontainers

Tag: `lesson-13`

Lessons 11 and 12 tested against a database installed on my machine. That needs a manual setup, leaves rows behind, and isn't the same on anyone else's machine. From this lesson on, every test that needs the database gets a MariaDB 11.7 in a Docker container, started by the tests themselves.

## What's in the tag

| File | What it is |
|---|---|
| `testsupport/SharedMariaDb.java` | The container: one static field with `@ServiceConnection` |
| `testsupport/IntegrationTest.java` | `@SpringBootTest` + test profile + the shared container, used by every full-context test |
| `testsupport/ContainerPerContext.java` | The first try, kept for comparison: the container as a `@Bean` |
| `lesson13/MemberRepositoryTest.java` | `@DataJpaTest` on the shared container |
| `lesson13/RollbackHidesTheFlushTest.java` | What a rolled-back test does and doesn't send to the database |
| `lesson13/SharedContainerTest.java` | Two contexts, one container |

Run everything with `./mvnw test`. You need Docker, nothing else.

## The connection: @ServiceConnection

```java
public interface SharedMariaDb {
    @ServiceConnection
    MariaDBContainer MARIADB = new MariaDBContainer("mariadb:11.7");
}
```

`@ServiceConnection` tells Spring Boot to take the database URL, username and password from the container instead of from `spring.datasource.*`. The container starts on a random free port, so there is nothing to configure: `application-test.yaml` no longer has a datasource at all. Flyway uses the same connection and builds the schema from V1 on every run.

The image is the same major version as production. An in-memory database would accept different SQL, and would not have MariaDB's CHECK constraints, generated columns or `utf8mb4_unicode_ci` collation, which lesson 12's tests depend on.

## How many containers?

My first version declared the container as a bean:

```java
@TestConfiguration(proxyBeanMethods = false)
public class ContainerPerContext {
    @Bean
    @ServiceConnection
    MariaDBContainer mariadb() {
        return new MariaDBContainer("mariadb:11.7");
    }
}
```

All 136 tests passed. Then I counted `Container mariadb:11.7 started` in the log: **7**. Spring's test framework caches application contexts, but every different combination of properties, mocks or imports is a new context, and each new context ran the `@Bean` method again. This suite has 7 distinct contexts.

A static field belongs to the class, not to a context. `@ImportTestcontainers(SharedMariaDb.class)` registers it in each context, and starting an already-running container does nothing. Measured on the same machine, image already pulled, full `./mvnw test`:

| | Containers | Time |
|---|---|---|
| `@Bean` per context | 7 | 130 s |
| static field | 1 | 73 s |

`SharedContainerTest` keeps it that way: two nested classes with different properties (so two contexts) must see the same JDBC URL.

The container is never stopped by the tests. Testcontainers starts a small companion container, Ryuk, which removes everything the JVM started once the JVM exits.

## @DataJpaTest

```java
@DataJpaTest
@ActiveProfiles("test")
@ImportTestcontainers(SharedMariaDb.class)
class MemberRepositoryTest { ... }
```

A slice like lesson 10's `@WebMvcTest`, for the other end: JPA, Flyway and the repositories; no controllers, no services. With a `@ServiceConnection` present, Boot 4 does not swap the DataSource for an embedded one. `MemberRepositoryTest` checks the derived queries on the real collation: owner first, then `"An", "binh", "Chi"`, case ignored.

`@DataJpaTest` is `@Transactional`: every test is rolled back.

## Rollback per test, and what it hides

`@Transactional` on a test class runs each test in a transaction that is rolled back at the end. The service's own `@Transactional` joins it. The database is clean for the next test without any cleanup code (`afterTheTestTheRowIsGone` calls `TestTransaction.end()` to show it).

The catch is that nothing commits, so Hibernate only sends SQL when something makes it flush:

```java
service.rename(member.getUuid(), "Lan N.");
// 0 UPDATEs: the transaction is the test's, and it hasn't ended

repository.findById(member.getId());
// still 0: findById answers from the persistence context, no SQL

service.get(member.getUuid());
// 1 UPDATE: a query on members makes Hibernate flush first (FlushMode.AUTO)
```

So a test can pass for the wrong reason. `aNameTooLongForTheColumnPassesIfNothingFlushes` renames a member to 101 characters (the column is `VARCHAR(100)`), reads it back with `findById`, and is green. `theSameTestWithAQueryFails` does the same and reads it back with a query: `Data too long for column 'name'`.

What I take from it:
- In a rolled-back test, call `repository.flush()` (or `entityManager.flush()`) before asserting anything that depends on the database.
- Tests about commits, such as lesson 11's `DirtyCheckingTest`, must not be `@Transactional`; they commit for real and clean up after themselves.
- Rollback only covers work on the test's thread. A request through a real HTTP server (`webEnvironment = RANDOM_PORT`) or an `@Async` method runs in another thread and another transaction, and commits.

## Running Docker on Windows without Docker Desktop

My Docker Engine runs inside WSL. A Windows JVM can't use the WSL socket, so the tests run from a WSL terminal with a Linux JDK 25 (`./mvnw test` on the same checkout). Testcontainers then finds `/var/run/docker.sock` on its own.

## Limits

- The suite still builds several Spring contexts (7 full ones when I counted, before this lesson's own tests added more), and each takes a few seconds to start. Fewer distinct test configurations would make it faster.
- The older API tests (lessons 06–09) are not `@Transactional` and leave rows in the container for the rest of the run. Nothing depends on that yet.
- The tests need Docker. On a machine without it, every database test fails at startup.
