# Lesson 10: Testing a Spring controller without starting the server

Tag: `lesson-10`

The earlier lessons tested the web layer with `@SpringBootTest`, which starts the whole application. This lesson adds a test slice that loads only the web layer, a Mockito mock for the service, and plain unit tests for the service itself.

## What's in the tag

| File | What it is |
|---|---|
| `lesson10/MemberControllerTest.java` | `@WebMvcTest(MemberController.class)` with a `@MockitoBean` service |
| `lesson10/UnstubbedMockTest.java` | My first 404 test, which got a 500 |
| `lesson10/SliceContentsTest.java` | Which beans the slice contains and which it doesn't |
| `member/MemberServiceTest.java` | The service with a real in-memory repository and `Clock.fixed`, no Spring |

Run everything with `./mvnw test`.

## What the slice loads

`@WebMvcTest(MemberController.class)` builds an application context with only what Spring MVC needs: the named controller, `@ControllerAdvice` classes, `WebMvcConfigurer`s, Jackson (including `JacksonModule` beans), filters and converters. Everything else (`@Service`, `@Repository`, ordinary `@Configuration`) is left out. `MockMvcTester` is ready to inject, and no server is started.

In this project:

| | Bean definitions |
|---|---|
| `@WebMvcTest(MemberController.class)` | 118 |
| `@SpringBootTest` | 213 |

`SliceContentsTest` pins the important ones: `MemberController`, `ApiExceptionHandler`, `ApiResponseWrapper`, `ApiVersionConfig` and `MoneyJsonModule` are present; `HealthController`, `InMemoryMemberRepository` and the `Clock` are not.

## A mock returns null

`MemberService` is replaced with `@MockitoBean`. My first test for "member not found" had no stubbing:

```java
mvc.get().uri("/api/v1/members/nobody")  // expected 404
```

It got 500 with code 1000. An unstubbed Mockito method returns `null` (or an empty collection, 0, false). `MemberResponse.from(null)` threw a `NullPointerException`, and the advice's catch-all turned it into a 500. `UnstubbedMockTest` keeps that version.

The test has to state the service's behaviour:

```java
when(members.get("nobody")).thenThrow(new AppException(ErrorCode.MEMBER_NOT_FOUND));
```

Then the answer is 404 with code 3000, and the test checks what it is about: that the web layer turns that exception into the right response.

## Proving what didn't happen

`verifyNoInteractions(members)` after a request with a blank name, or to `/api/v2/members`, shows the request was stopped before the service. That is hard to show with the full application.

## Three kinds of test

| Kind | Proves | Example |
|---|---|---|
| `@WebMvcTest` + `@MockitoBean` | Status codes, envelope, JSON names, validation, versioning | `MemberControllerTest` |
| Plain JUnit | The service's rules: trimming, the clock, not found | `MemberServiceTest` |
| `@SpringBootTest` | The real beans are wired together | `lesson08/EnvelopeTest` |

## Limits

- A slice test passes even if `MemberService` were not a bean in the real application: by default `@MockitoBean` adds a bean when none exists. Only the `@SpringBootTest` group would catch that.
- Each distinct set of `@MockitoBean`s, `@Import`s, properties or profiles is a separate cached context. The whole suite currently starts 7 contexts for 106 tests (measured with `logging.level.org.springframework.test.context.cache=DEBUG`).
- Repository tests against a real MariaDB arrive with Testcontainers in lesson 13.
