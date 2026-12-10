# Lesson 18: Closing an event while someone adds an expense

Tag: `lesson-18`

Events arrive. An event groups expenses (a trip, a month), and when it's over, it's closed: its expenses become read-only, apart from the "settled" flag. "If the event is closed, refuse" looks like one `if`. With two requests at the same moment, it isn't.

## What's in the tag

| File | What it is |
|---|---|
| `event/Event.java`, `EventRepository.java` | The entity, with `@Version`; the totals query; locking finders |
| `event/EventService.java`, `EventController.java` | List (`?closed=`), get, create, update, close, delete |
| `event/EventLocks.java` | Locks an event's row before a write to one of its expenses |
| `expense/ExpenseService.java` | Every write to an expense in an event goes through the lock; assign to an event, remove, set settled |
| `api/ApiExceptionHandler.java` | Lock and version conflicts answer 409 (1005) |
| `db/migration/V6__event_version.sql` | The `version` column |
| `lesson18/EventRaceTest.java` | Two threads, one closing, one writing; the order is set by latches |
| `lesson18/EventApiTest.java` | The endpoints and their rules (9000–9003) |

## Check, then write

The first version of "add a share" did what any service does:

```java
Expense expense = load(uuid);
if (expense.getEvent().isClosed()) throw new AppException(EVENT_CLOSED);
expense.addShare(member, amount, now);
```

`EventRaceTest.checkThenWriteWithoutALockPutsAShareIntoAClosedEvent` runs it on a second thread and stops it between the check and the write. The main thread closes the event and commits. The second thread then continues: the event was open when it looked, so it adds the share and commits.

Result: a closed event with 3 shares when it was closed and 4 now. Nothing failed. The read was correct when it happened; it just wasn't true anymore when the write committed.

## Lock the row the rule is about

The rule is about the event, so the event's row is what both sides lock:

```java
// EventLocks
entityManager.refresh(event, LockModeType.PESSIMISTIC_WRITE,
        Map.of("jakarta.persistence.lock.timeout", 3000));
// SELECT ... FROM events WHERE id = ? FOR UPDATE WAIT 3
```

Every write to an expense in an event calls `requireOpen(expense.getEvent())` first: lock, re-read, refuse if closed. `close` locks the same row. Whichever comes second waits for the first to commit:

- the write was first: the close waits (more than 300 ms in `withTheLockTheCloseWaitsForTheWrite`), and the share is in before the event closes;
- the close was first: the write reads `is_closed = 1` after the wait and answers 9001 (`afterTheCloseTheAppRefusesTheWrite`).

Either way the result is one of the two orders you'd get without any concurrency. That's the whole point of the lock.

`refresh`, not a locking query: the expense's entity graph has already loaded the event, and a query would hand back that same object from the persistence context instead of the row it just read.

## MariaDB refuses a stale lock

The first version of the test expected exactly that: thread A loads the expense (event open), B closes and commits, A locks the event and finds it still "open" in memory. The test failed differently:

```
Record has changed since last read in table 'events'
```

MariaDB 11.7 turns `innodb_snapshot_isolation` on by default (the test checks it). Under REPEATABLE READ, a transaction that read a row and then tries to lock or update it after someone else committed a change to it gets error 1020. The database refuses to let the transaction act on a version of the row it never saw.

Hibernate turns it into `SnapshotIsolationException`, which Spring doesn't translate into any of its `*LockingFailureException`s. Without a handler it's a 500. `ApiExceptionHandler` looks for it in the cause chain and answers 409, like the other conflicts (`andTheApiAnswers409`). A retry starts a new transaction, sees the closed event, and gets 9001.

On MySQL, or MariaDB with the setting off, the locking read returns the latest row, and the `refresh` above is what keeps the entity in step with it.

## A lock that is held too long

`FOR UPDATE WAIT 3`: a request doesn't wait forever for another one. `aLockHeldTooLongIsA409AfterThreeSeconds` holds the lock for 5 seconds on one thread; the close on the other gets 409 after about 3, and the event stays open. `EventLocks` is a `@Repository`, so Spring translates the timeout into `PessimisticLockingFailureException`.

## Two edits of the same event

Locking every event edit would be too much: two people renaming the same trip at the same moment is rare, and the cost is only a lost rename. `@Version` is enough:

```sql
UPDATE events SET name = ?, ..., version = 1 WHERE id = ? AND version = 0
```

The second edit made from version 0 matches no row, and Spring throws `ObjectOptimisticLockingFailureException`: 409, "Reload and try again" (`twoEditsFromTheSameVersionCannotBothWin`). The first edit is kept, not overwritten.

| Situation | Tool | Why |
|---|---|---|
| A rule that another row decides (closed event, expense writes) | Pessimistic lock on that row | The check and the write must not be split |
| Two edits of the same row | `@Version` | Rare, and a retry is cheap |

## The rules

| Code | When |
|---|---|
| 9000 | The event doesn't exist (or isn't yours) |
| 9001 | The event is closed: edit, close again, delete, or any write to its expenses except `PUT /expenses/{uuid}/settled` |
| 9002 | An expense's time is outside the event's dates (create with `eventUuid`, `PUT /expenses/{uuid}/event`) |
| 9003 | New dates would leave one of the event's expenses outside |
| 1005 | A conflict: lock timeout, version mismatch, row changed since read |

Deleting an open event keeps its expenses, without an event. The database would do it by itself (`ON DELETE SET NULL`), but expenses already in the persistence context would still point at the deleted event and the next flush would fail. `ExpenseRepository.removeFromEvent` runs a bulk update first and clears the context.

`GET /expenses` takes `eventUuid` and `looseOnly=true`. Each expense carries `eventUuid`, `eventName` and `eventIsClosed`, which were null until now.

## Limits

- Settling an expense doesn't settle its shares; the share-level flag stays per share.
- No expense update endpoint yet, so 9002 isn't checked on a change of time.
- The lock covers this app only. A script that writes to `shares` directly skips it.
