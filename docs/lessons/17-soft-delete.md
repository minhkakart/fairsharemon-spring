# Lesson 17: Soft delete without a global filter

Tag: `lesson-17`

Members, categories and tags can now be deleted. None of them is ever removed from the database: old expenses point at them, and the history must keep showing who paid and what for. This lesson is about where the "deleted" rule lives: in a global filter that Hibernate adds to every query, or in each query that needs it.

## What's in the tag

| File | What it is |
|---|---|
| `member/MemberService.java`, `MemberController.java` | `DELETE /members/{uuid}`; the owner can't be deleted (3001) |
| `category/CategoryService.java`, `CategoryController.java` | List, get, create, update, make default, delete; 4000–4002 |
| `tag/TagService.java`, `TagController.java` | List, get, create, rename, delete; 5000–5001; a deleted tag created again comes back |
| `db/migration/V5__one_default_category.sql` | At most one default category per ledger, held by the database |
| `lesson17/GlobalFilterTest.java` | An old expense whose payer is deleted, read with and without a global filter |
| `lesson17/DefaultCategoryTest.java` | V5's rules, and the order Hibernate sends two UPDATEs in |
| `lesson17/SoftDeleteApiTest.java` | The endpoints |
| `src/test/java/io/github/minhkakart/elsewhere/lesson17/Filtered.java` | The global-filter mappings, outside the app's package |

## The global filter

Hibernate offers two ways to make deleted rows invisible everywhere:

```java
@Entity @Table(name = "members")
@SQLRestriction("is_deleted = 0")          // added to every SQL statement on this table
class RestrictedMember { ... }

@Entity @Table(name = "members")
@SoftDelete(columnName = "is_deleted")      // remove() becomes an UPDATE, and every read skips the row
class SoftMember { ... }
```

Convenient: no `DeletedFalse` in any repository method. `GlobalFilterTest` maps the real `members` and `expenses` tables that way, creates an expense, soft-deletes its payer, and reads the expense back:

| Mapping | Reading the old expense's payer |
|---|---|
| `@SQLRestriction`, lazy `@ManyToOne` | Touching the payer throws `EntityNotFoundException: No row with the given identifier exists` |
| `@SQLRestriction`, `left join fetch` | `payer` is `null` |
| `@SQLRestriction`, a query with `join e.payer` | **The expense is gone from the result** |
| `@SoftDelete`, lazy `@ManyToOne` | `payer` is `null` |

The filter doesn't know that "hide deleted members from the member list" and "show who paid this expense last year" are different questions. It answers both the same way, and the history loses rows or crashes.

## Explicit instead

The entities keep a plain `deleted` field, and each repository method says whether it wants deleted rows:

```java
Optional<Member> findByUuidAndUserIdAndDeletedFalse(String uuid, Long userId);   // pick a payer
Optional<Member> findByUuidAndUserId(String uuid, Long userId);                  // show history
```

A deleted member is gone from `GET /members` (unless `includeDeleted=true`) and can't be chosen as a payer (6001) or given a share (7001). But `GET /expenses/{uuid}` still shows them, with `isDeleted: true`. More words in the repository, no surprises in the history.

## Exactly one default category

"At most one" is in the database (V5):

```sql
ADD COLUMN default_user_id BIGINT UNSIGNED AS (IF(is_default = 1 AND is_deleted = 0, user_id, NULL)) PERSISTENT,
ADD UNIQUE KEY ux_categories_one_default (default_user_id),
ADD CONSTRAINT ck_categories_default_not_deleted CHECK (NOT (is_default = 1 AND is_deleted = 1));
```

`default_user_id` is the user id on the default row and NULL on every other one, and a unique index ignores NULLs. "At least one" is the service's job: the default can't be deleted (4002), and `PUT /categories/{uuid}/default` moves it.

Moving it is where the database rule bit back:

```java
Category next = categories.findById(travelId);     // loaded first
Category current = categories.findById(generalId);
current.unsetDefault();                            // written first
next.makeDefault();
categories.flush();   // Duplicate entry '1' for key 'ux_categories_one_default'
```

Hibernate sends the UPDATEs in the order the entities entered the persistence context, not in the order of the lines that changed them. Travel's UPDATE runs first, and for one statement the ledger has two defaults. MariaDB checks a unique key as soon as a row changes, not at commit, so it refuses. Loaded the other way round, the same code passes. The service loads the new default first (it has to check it exists), so it flushes right after unsetting the old one.

## Deleted tags come back

`POST /tags` with the name of a deleted tag reactivates that tag (the most recently deleted one, if there are several) instead of creating a new row. It keeps its uuid, so filtering expenses by it shows the old ones too. An active tag with the name: 5001. Names compare without regard to case, like the database's collation.

Categories don't do that: a new category with a deleted one's name is a new category. A deleted category can have a different color and icon; bringing it back silently would surprise.

## Limits

- No restore endpoint for members or categories; the reference API has none.
- Deleting a member doesn't touch their shares in open expenses. Lesson 18 (events) decides what a closed event allows.
