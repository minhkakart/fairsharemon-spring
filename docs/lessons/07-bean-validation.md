# Lesson 07: Bean Validation beyond @NotNull

Tag: `lesson-07`

This lesson checks requests before they reach a service: member names, and the request for a new expense with its list of shares. It also adds the first custom constraint, because the built-in one disagreed with the `Money` type about what a valid amount is.

## What's in the tag

| File | What it is |
|---|---|
| `member/CreateMemberRequest.java`, `UpdateMemberRequest.java` | `@NotBlank @Size(max = 100)` on the name |
| `member/MemberController.java` | `@Valid @RequestBody` on create and rename |
| `expense/CreateExpenseRequest.java`, `CreateShareInput.java` | The request for a new expense and its shares. The endpoint comes with the database; this lesson fixes the shape |
| `expense/VndAmount.java`, `VndAmountValidator.java` | Custom constraint: an amount `Money` would accept |
| `expense/DistinctMembers.java`, `DistinctMembersValidator.java` | Custom constraint on the list: no member twice |
| `money/Money.java` | New `Money.isValidAmount(BigDecimal)` |
| `lesson07/MemberValidationTest.java` | The members API rejecting blank and too-long names |
| `lesson07/ExpenseRequestValidationTest.java` | Calls the `Validator` by hand on the expense request |
| `lesson07/WhereTheAmountFailsTest.java` | The same bad amount sent to a request with `Money` and to one with `BigDecimal` |

Run everything with `./mvnw test`.

## Validating a request body

```java
public ResponseEntity<MemberResponse> create(@Valid @RequestBody CreateMemberRequest request)

public record CreateMemberRequest(@NotBlank @Size(max = 100) String name) {}
```

Spring Boot's validation starter (added in lesson 05) provides the validator. With `@Valid`, a request that breaks a constraint never reaches the method: Spring throws `MethodArgumentNotValidException`, which carries one field error per broken constraint (`name: must not be blank`).

`@Size` counts the name before the service strips the spaces around it. A name of 100 letters plus a space is rejected, which is fine.

## Nested lists

```java
@DistinctMembers List<@Valid @NotNull CreateShareInput> shares
```

- `@Valid` on the element type makes the validator go into each share. Violations come back with a path: `shares[1].amount`.
- Without it, nothing inside the shares is checked, and nothing warns you (`withoutValidTheSharesAreNotCheckedAtAll`).
- `@NotNull` on the element type catches a `null` in the list: `shares[1].<list element>: must not be null`.
- A missing list (`null`) is allowed: the service will add the owner's share later.

## Where the amount rule lives

The rule: an amount is a whole number of dong, 0 or more. Lesson 01 put it in the `Money` record's constructor.

**Try 1: `Money` in the request.** A negative amount, or 50000.5, makes the constructor throw while Jackson is reading the body. Spring reports `HttpMessageNotReadableException`: still a 400, but there is no field error, so nobody can tell the client which field was wrong.

**Try 2: `BigDecimal` with `@PositiveOrZero @Digits(integer = 16, fraction = 0)`.** Now it's a field error. But `@Digits` looks at the number as written: `50000.00` has two digits after the point and is rejected, while `new Money(new BigDecimal("50000.00"))` is simply 50000 (`digitsWithNoFractionRejectsAWholeNumberWrittenWithTrailingZeros`). The React frontend sends `50000`, but another client could reasonably send `50000.00`.

**Try 3: a custom constraint that asks `Money`.**

```java
public class VndAmountValidator implements ConstraintValidator<VndAmount, BigDecimal> {
	public boolean isValid(BigDecimal amount, ConstraintValidatorContext context) {
		return amount == null || Money.isValidAmount(amount);
	}
}
```

`Money.isValidAmount` is true exactly when the constructor would succeed. `vndAmountAndMoneyAgree` checks both on `0`, `50000`, `50000.00`, `5E+4`, `50000.5`, `0.001`, `-1` and `-0.00`.

A custom constraint is three pieces: the annotation (with `message`, `groups`, `payload`), `@Constraint(validatedBy = ...)` pointing at the validator, and the `ConstraintValidator` itself. `ElementType.TYPE_USE` in `@Target` lets it go on a type argument as well.

## What stays out of annotations

Annotations check the shape of the data. Anything that needs to look something up belongs in the service:

- the payer and every share's member belong to this ledger and are not deleted;
- the event exists, is still open, and contains the expense time;
- free-tier limits.

Those come with the database (lessons 14–16) and with usage limits (lesson 26).

## Limits

- What the client receives today is Boot's default error body, `{"timestamp":...,"status":400,"error":"Bad Request","path":"/api/v1/members"}`, with no field in it. Lesson 08 maps `MethodArgumentNotValidException` into the app's error envelope.
- The messages are the validator's English defaults. Localized messages come in lesson 28.
- There is no upper bound on an amount yet; the database column will set one.
- Validation groups and method validation on `@PathVariable`/`@RequestParam` are not used yet.
