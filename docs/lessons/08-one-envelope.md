# Lesson 08: One envelope for every response

Tag: `lesson-08`

The frontend reads one response shape for everything. This lesson adds it: successes are wrapped by a `ResponseBodyAdvice`, failures are written by a `@RestControllerAdvice`, and every failure carries a stable error code.

## What's in the tag

| File | What it is |
|---|---|
| `api/ApiResult.java`, `api/ApiError.java` | The envelope |
| `api/ErrorCode.java` | Error codes, with their HTTP status and message |
| `api/AppException.java` | An error meant for the client, carrying its code |
| `api/ApiExceptionHandler.java` | `@RestControllerAdvice` extending `ResponseEntityExceptionHandler` |
| `api/ApiResponseWrapper.java` | `ResponseBodyAdvice` that wraps successful JSON bodies |
| `member/MemberService.java`, `MemberController.java` | An unknown uuid now throws `AppException(MEMBER_NOT_FOUND)` instead of returning an empty `Optional` |
| `lesson08/EnvelopeTest.java` | The real application's answers, success and failure |
| `lesson08/CatchAllTrapTest.java` | The first version of the advice, and a wrapper that breaks on `String` |

Tests from lessons 02 and 06 now read `$.data....` instead of the bare body.

## The shape

```json
{"data":{"uuid":"...","name":"Lan",...},"isSuccess":true,"error":null}
{"data":null,"isSuccess":false,"error":{"code":3000,"message":"Member not found."}}
{"data":null,"isSuccess":false,"error":{"code":1001,"message":"The submitted data is invalid.","fields":{"name":["must not be blank"]}}}
```

The HTTP status still tells the truth (201, 400, 404...). `fields` only appears for validation errors.

| Code | Status | Meaning |
|---|---|---|
| 1000 | 500 | Unexpected error |
| 1001 | 400 | The request was rejected (validation, unreadable body, any other 4xx Spring raises) |
| 1002 | 401 | Not signed in (Part 4) |
| 1003 | 404 | No such URL |
| 1004 | 403 | Not allowed (Part 4) |
| 3000 | 404 | No such member, or not yours |

Codes are part of the contract. They are never renumbered; new ones are added in a block per feature.

## Why not ProblemDetail

Spring Framework supports RFC 9457 `ProblemDetail` out of the box (`spring.mvc.problemdetails.enabled=true` in Boot). For a new API I would use it. This backend serves a frontend that already reads `{data, isSuccess, error}`, so the envelope stays.

## Successes: ResponseBodyAdvice

`ApiResponseWrapper.beforeBodyWrite` wraps any body that isn't already an `ApiResult` when the status is 2xx. Three limits are deliberate:

- `basePackageClasses = FairsharemonSpringApplication.class`: only this app's controllers. Tools that bring their own controllers (Swagger UI in lesson 09) are left alone.
- Only the Jackson converter. A method returning `String` is written by `StringHttpMessageConverter`, which cannot write an `ApiResult`; wrapping it fails with a `ClassCastException` (`wrappingAStringBodyBreaks`).
- Never on a status of 300 or more, so an error is never labelled `isSuccess: true`.

## Failures: @RestControllerAdvice

My first version had a single handler:

```java
@ExceptionHandler(Exception.class)
ResponseEntity<Object> anything(Exception ex) { ... 500 ... }
```

It also caught the exceptions Spring MVC raises itself. `CatchAllTrapTest` runs the same requests against it and against the final handler:

| Request | Catch-all only | `ApiExceptionHandler` |
|---|---|---|
| `GET /notez` (typo) | 500 | 404 |
| `DELETE /notes` (no such method) | 500 | 405 |
| `POST /notes` with `{"text":` | 500 | 400 |

In the real application an unknown URL raises `NoResourceFoundException`; in the standalone test it is `NoHandlerFoundException`. Both reach the advice.

`ApiExceptionHandler` extends `ResponseEntityExceptionHandler`, which already has an `@ExceptionHandler` for 20 Spring MVC exceptions, each with the right status. By default it writes a `ProblemDetail`. Two overrides change only the body:

- `handleMethodArgumentNotValid`: code 1001 with `fields`, one entry per field path (`shares[1].amount` for nested lists).
- `handleExceptionInternal`: every other Spring MVC exception, with `ErrorCode.forStatus(status)`.

The `@ExceptionHandler(Exception.class)` is still there, but now it only sees exceptions nobody else handles, and it logs them.

## Limits

- Messages are English. Localized messages, with Vietnamese as the default, come in lesson 28.
- Exceptions thrown in a servlet filter happen before `DispatcherServlet` and never reach `@RestControllerAdvice`. The security filter in Part 4 will need its own handling.
- A 405 or 415 gets code 1001 ("the request was rejected"); the contract has no code of its own for them.
- The health endpoint returns `{"data":{"status":"UP"},...}`.
