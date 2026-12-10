# Lesson 16: Dynamic filters and safe paging

Tag: `lesson-16`

The expense list gets filters (time range, category, tag, settled) and a paged version. The filters are built with Spring Data **Specifications**, one condition per filter that is set. The paging takes its own parameters, checked against a whitelist, instead of handing Spring Data's `Pageable` straight to the client.

## What's in the tag

| File | What it is |
|---|---|
| `expense/ExpenseFilter.java` | The filter query parameters, all optional |
| `expense/ExpenseSpecifications.java` | The WHERE clause, built from the filter |
| `expense/PageQuery.java` | `page`, `pageSize`, `sort`, validated; the sort pattern is the whitelist |
| `api/PagedResult.java` | `items`, `page` (from 1), `pageSize`, `totalCount`, `totalPages` |
| `expense/ExpenseRepository.java` | Now also a `JpaSpecificationExecutor`, with the entity graph on `findAll` |
| `expense/ExpenseController.java` | `GET /expenses` (filtered list), `GET /expenses/paged` |
| `lesson16/ExpenseFilterAndPageTest.java` | Every filter, two pages, the whitelist |
| `lesson16/RawPageableTest.java` | The first version, with a raw `Pageable`, kept as a test |
| `lesson16/PageCostTest.java` | The SQL statements one filtered page costs |

## Two endpoints

`GET /api/v1/expenses` still returns the whole list, newest first: the web client reads it as an array, so its shape doesn't change. It now takes the filters:

```
GET /api/v1/expenses?categoryUuid=...&tagUuid=...&settled=false
                    &from=2026-12-01T00:00:00%2B07:00&to=2026-12-31T23:59:59%2B07:00
```

`GET /api/v1/expenses/paged` takes the same filters plus `page` (from 1), `pageSize` (1 to 50, default 20) and `sort` (`expenseTime`, `name` or `createdAt`, then `,asc` or `,desc`; default `expenseTime,desc`), and returns a `PagedResult`.

## Specifications

```java
List<Specification<Expense>> conditions = new ArrayList<>();
conditions.add((root, query, cb) -> cb.equal(root.get("userId"), userId));
if (filter.settled() != null) {
    conditions.add((root, query, cb) -> cb.equal(root.get("settled"), filter.settled()));
}
...
return Specification.allOf(conditions);
```

A filter that isn't set adds nothing to the SQL. The alternative, one `@Query` with `(:settled IS NULL OR e.settled = :settled)` for every filter, puts every condition in every query and gives the database a harder plan to choose.

The tag filter is an `EXISTS` subquery, not a join on the main query. With one tag uuid, a join matches at most one row per expense. Filtering by several tags, though, would repeat an expense once per matching tag, in the page and in the count. `EXISTS` keeps one row per expense either way.

`Specification.allOf` combines a list of them with AND.

## The raw Pageable, and why it's only a test

Spring Data can bind `page`, `size` and `sort` from the query string straight into a `Pageable` controller parameter. `RawPageableTest` does exactly that, and shows what the client gets:

| Request | What happens |
|---|---|
| `?page=1&size=4` | The **second** page: `Pageable` counts from 0 |
| `?size=1000000` | 2000 rows, without a word: the default `max-page-size` |
| `?sort=payer.name` | Works: a sort across a join, on a column with no index |
| `?sort=nope` | **500**, `PropertyReferenceException: No property 'nope' found for type 'Expense'; Did you mean 'name'` |

None of these is an SQL injection: Spring Data checks every sort property against the entity. But every field and every path the entity reaches becomes part of the API, a typo is a server error, and the page numbering differs from the `PagedResult` the client reads.

`PageQuery` turns that into a contract:

```java
public record PageQuery(
        @Min(1) Integer page,
        @Min(1) @Max(50) Integer pageSize,
        @Pattern(regexp = "(expenseTime|name|createdAt)(,(asc|desc))?") String sort) { ... }
```

`sort=nope`, `sort=payer.name`, `sort=name;drop`, `pageSize=51`, `page=0`: 400 with code 1001, before any query runs. `pageSize` stops at 50, the batch fetch size from lesson 14, so the shares and the tags of a page are still one SELECT each.

`PageQuery.toPageable()` always adds `id DESC` after the requested sort. Several expenses can have the same `expenseTime`; without a unique last key, MariaDB may return equal rows in any order, and a row could appear on two pages or on none.

## What a page costs

Four statements, checked in `PageCostTest` (page 2 of a tag filter over 30 expenses): the page query with payer and category joined by the entity graph, one `COUNT(*)` with the same WHERE, then one batch for the shares and one for the tags.

## Limits

- `eventUuid` and `looseOnly` filters arrive with events (lesson 18).
- Offset paging gets slower deep into a long list (`LIMIT 20 OFFSET 100000` still reads 100 020 rows). A ledger has hundreds of expenses, not millions; keyset paging would be the next step if that changed.
