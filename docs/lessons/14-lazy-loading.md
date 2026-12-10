# Lesson 14: Relations, lazy loading and N+1

Tag: `lesson-14`

Expenses arrive: an expense has a payer and a category (`@ManyToOne`), shares (`@OneToMany`), and tags (`@ManyToMany`). This lesson is about what those relations cost when they are read: how many SQL statements one list page sends, and what happens when a relation is touched after the transaction is over.

## What's in the tag

| File | What it is |
|---|---|
| `expense/Expense.java`, `expense/Share.java` | The aggregate: an expense and its shares, saved together |
| `category/Category.java`, `tag/Tag.java` | The two lookups an expense points at |
| `money/MoneyConverter.java` | `Money` ↔ `DECIMAL`, applied to every `Money` field |
| `expense/ExpenseRepository.java` | A plain finder and the same finder with an `@EntityGraph` |
| `expense/ExpenseQueryService.java` | Reads and maps inside one read-only transaction |
| `expense/ExpenseController.java` | `GET /api/v1/expenses` and `GET /api/v1/expenses/{uuid}` |
| `db/migration/V4__share_settlement.sql` | `is_settled` and `settled_at` on shares |
| `lesson14/NPlusOneTest.java` | The statement count, before and after the fix |
| `lesson14/LazyLoadingTest.java` | `LazyInitializationException`, proxies, and the API with open-in-view off |
| `lesson14/ExpenseApiTest.java` | The JSON of both endpoints |

## Every relation is LAZY

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "payer_member_id")
private Member payer;
```

`@ManyToOne` is EAGER by default in JPA. Eager means "always load it", for every query, whether the caller needs the payer or not, and for a list that often means one extra SELECT per row anyway. With LAZY, the expense holds a **proxy** for the payer: an object that knows only the id (the id is in the expense row itself) and loads the rest the first time a getter needs it.

`@OneToMany` and `@ManyToMany` are LAZY by default already. `shares` has `cascade = ALL` and `orphanRemoval = true`: shares are part of the expense, created only through `Expense.addShare`, and saved with it.

## N+1: counted

`NPlusOneTest` builds a ledger (4 members, 2 categories, 3 tags, N expenses with 3 shares and 2 tags each), flushes it, empties the persistence context, then counts the statements Hibernate prepares while the list is mapped to responses.

The first version, a plain finder then `ExpenseSummaryResponse.from` for each expense:

| Expenses | Statements |
|---|---|
| 5 | 1 + 2 categories + 4 payers + 5 share lists + 5 tag sets = **17** |
| 20 | 1 + 2 + 4 + 20 + 20 = **47** |

The count grows with the page. Categories and payers stop at 2 and 4 only because the persistence context keeps each one after its first load; a ledger with more people would pay more.

The fix has two parts.

**1. An entity graph for the to-one relations.**

```java
@EntityGraph(attributePaths = {"payer", "category"})
List<Expense> findWithPayerAndCategoryByUserIdOrderByExpenseTimeDesc(Long userId);
```

The words between `find` and `By` are only a description: the WHERE and ORDER BY are the same as the plain finder. The graph turns payer and category into LEFT JOINs of the main query.

**2. Batch fetching for the collections.**

```yaml
spring.jpa.properties.hibernate.default_batch_fetch_size: 50
```

When the first expense's shares are touched, Hibernate loads the shares of up to 50 expenses in the persistence context with one `WHERE expense_id IN (...)`. Same for tags.

| Expenses | Statements |
|---|---|
| 5 | **3** |
| 20 | **3** |

The three statements, from the log:

```sql
select e1_0.id, ..., c1_0.name, ..., p1_0.name, ... from expenses e1_0
  left join categories c1_0 ... left join members p1_0 ... where e1_0.user_id=? order by e1_0.expense_time desc
select ... from shares s1_0 where s1_0.expense_id in (?,?,?, ...) order by s1_0.id
select ... from expense_tags t1_0 join tags t1_1 on t1_1.id=t1_0.tag_id where t1_0.expense_id in (?,?,?, ...)
```

Why not put the collections in the graph too? Two collections in one query is a cartesian product: 3 shares × 2 tags = 6 rows per expense. And with a fetched collection, Hibernate can't apply LIMIT in SQL: it pages in memory, after loading every row. Lesson 16 needs real paging. One join for the to-ones and one batch per collection stays at 3 statements and pages correctly.

## LazyInitializationException

`spring.jpa.open-in-view` is `true` by default in Spring Boot (with a warning in the log). It keeps the persistence context open until the HTTP response is written, so a lazy relation touched by Jackson during serialization quietly sends more SQL, from the web layer, outside any transaction.

This app sets it to `false`. The persistence context then ends with the service's transaction, and touching an unloaded relation after that throws:

```java
Expense expense = expenses.findByUserIdOrderByExpenseTimeDesc(userId).getFirst(); // no transaction here
expense.getShares().size();      // LazyInitializationException
expense.getPayer().getId();      // fine: the proxy has the id
expense.getPayer().getName();    // LazyInitializationException
```

So `ExpenseQueryService` is `@Transactional(readOnly = true)` and maps entities to response records **inside** the method. The controller receives records, which have nothing lazy left in them.

## Tests that hide the exception

`LazyLoadingTest` is not `@Transactional`. A test transaction keeps the persistence context open for the whole test, and every lazy load succeeds inside it: `ExpenseApiTest.insideATestTransactionLazyLoadingAlwaysWorks` shows the same line that throws in `LazyLoadingTest` passing. Lazy-loading tests commit their data and delete it afterwards.

## The responses

`total` is never stored: it is the sum of the shares, computed in `Expense.total()`. The event fields (`eventUuid`, `eventName`, `eventIsClosed`) are in the JSON already and stay `null` until events exist. An unknown expense, or another user's, is 404 with code 6000.

## Limits

- No create, update or delete for expenses yet: lesson 15 adds them, with transaction rules.
- No filters or paging: lesson 16.
- The batch size covers up to 50 expenses per statement; a page of 51 would send one more SELECT per collection. Lesson 16's page size stays below it.
