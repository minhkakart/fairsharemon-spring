# Lesson 15: What @Transactional really does

Tag: `lesson-15`

Expenses can now be created, with all their shares in one request, and shares can be added, changed and removed. Each of those is one transaction. This lesson is about the rules of `@Transactional` that decide whether "one transaction" is really true: which exceptions roll back, which calls get a transaction at all, and what `readOnly` changes.

## What's in the tag

| File | What it is |
|---|---|
| `expense/ExpenseService.java` | Create an expense with its shares; delete it; add, change, delete a share |
| `expense/ExpenseController.java` | `POST /expenses`, `DELETE /expenses/{uuid}`, `POST/PUT/DELETE /expenses/{uuid}/shares/...` |
| `api/ErrorCode.java` | 6001–6003 (payer, category, tag not usable), 7000–7003 (shares) |
| `db/demo/R__demo_user.sql` | The demo ledger gets a default category, "General" |
| `lesson15/Traps.java` | Small test beans, each walking into one trap |
| `lesson15/TransactionTrapsTest.java` | The traps, checked against the database after each call |
| `lesson15/RollbackOnAllExceptionsTest.java` | The same checked exception, with Spring's 6.2 switch on |
| `lesson15/ExpenseWriteApiTest.java` | The write endpoints and their error codes |

## The rules of an expense

- No payer in the request: the ledger owner paid. No category: the ledger's default category.
- The payer, the category, every tag and every share's member must be active and belong to this ledger. Otherwise 400 with 6001, 6002, 6003 or 7001, and **nothing is saved**.
- A member has at most one share per expense (7003).
- The owner always has a share. If the request doesn't name them, a 0 ₫ share is added. That share can change its amount, but not its member, and it can't be deleted (7002).
- `total` is the sum of the shares, never stored.

All of `create` is one transaction: the class-level `@Transactional` on `ExpenseService`. Every failure is an `AppException`, which extends `RuntimeException`. That matters.

## Trap 1: a checked exception commits

```java
@Transactional
public void importChecked(...) throws ReceiptUnreadableException {   // extends Exception
    saveTheExpense(...);
    throw new ReceiptUnreadableException();
}
```

The caller gets the exception. The expense is in the database (`aCheckedExceptionCommitsWhatWasSavedBeforeIt`).

By default Spring rolls back only on `RuntimeException` and `Error`. A checked exception is treated as a business outcome the method declared, and the transaction **commits**. The same method throwing `IllegalStateException` leaves nothing behind.

Three ways out:

| Fix | Scope |
|---|---|
| Throw unchecked exceptions from services (this app: `AppException`) | Everywhere |
| `@Transactional(rollbackFor = Exception.class)` | One method or class |
| `@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)` | The whole application (Spring Framework 6.2+) |

The last one is tested in `RollbackOnAllExceptionsTest`. Declaring `@EnableTransactionManagement` yourself makes Spring Boot's own transaction setup step aside, so the test sets `proxyTargetClass = true` to keep Boot's class-based proxies.

## Trap 2: self-invocation

```java
public boolean renameThroughThis(long id, String name) {
    return renameInTransaction(id, name);          // a plain Java call
}

@Transactional
public boolean renameInTransaction(long id, String name) { ... }
```

`@Transactional` works through a proxy: Spring wraps the bean, and the wrapper starts the transaction before calling the real method. A call from inside the bean, `this.renameInTransaction(...)`, never passes through the wrapper. No transaction: `isActualTransactionActive()` is `false`, `findById` returns a detached entity, and the rename goes nowhere (`throughThisThereIsNone`). The same method called from outside the bean works.

The same applies to `private` methods: the proxy can't intercept them, so `@Transactional` on one does nothing.

## Trap 3: catching the inner exception

```java
@Transactional
public void renameAndSwallow(long id, String name) {
    members.findById(id).orElseThrow().rename(name);
    try { strict.refuse(); }                       // another bean, @Transactional, throws
    catch (IllegalStateException ignored) { }
}
```

`strict.refuse()` joins the outer transaction (propagation `REQUIRED`, the default). When its exception passes through its proxy, the **whole** transaction is marked rollback-only, before the outer method catches anything. The outer method returns normally, Spring tries to commit, and throws `UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollback-only`. The rename is gone.

With `propagation = REQUIRES_NEW` on the inner method, it runs in its own transaction (on a second connection), only that one rolls back, and the outer rename commits.

## Trap 4: readOnly

`ExpenseQueryService` is `@Transactional(readOnly = true)`. What that does, on this stack:

| In a readOnly transaction | Result |
|---|---|
| Change a loaded entity | Not saved, no error |
| Change it and call `flush()` | Still not saved, no error |
| Plain SQL `UPDATE` through `JdbcTemplate` | MariaDB refuses: `Cannot execute statement in a READ ONLY transaction` |

Spring tells Hibernate the session is read-only: flush mode becomes MANUAL and entities are loaded read-only, without the snapshot dirty checking compares against. That saves memory and time on reads. Spring also marks the JDBC connection read-only, and MariaDB enforces it. So `readOnly` is a promise the code must keep: a write in a read-only method is lost silently if it goes through JPA.

## Too many connections

This lesson added a test context, and the full suite started failing: a `REQUIRES_NEW` test waited 30 s for a connection and died with MariaDB error 1040, "Too many connections". Spring's test context cache keeps every distinct context alive (16 here), each with its own Hikari pool, and Hikari fills a pool to its maximum, 10, and keeps it. 16 × 10 = 160 connections against MariaDB's default limit of 151. The test profile now sets `spring.datasource.hikari.maximum-pool-size: 4`.

## Limits

- `eventUuid` in the create request is accepted and ignored until events arrive (lesson 18).
- No update of an expense's general fields yet; no audit log (Part 5).
- No filters or paging on the list: lesson 16.
