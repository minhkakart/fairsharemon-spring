# Lesson 09: Swagger and API versioning in Spring Boot 4

Tag: `lesson-09`

This lesson adds Swagger UI (springdoc-openapi 3) and moves the `/api/v1` prefix to Spring Framework 7's built-in API versioning. Both needed a correction: the versioning property applied to every URL, and the generated document described responses the API never sends.

## What's in the tag

| File | What it is |
|---|---|
| `pom.xml` | `springdoc-openapi-starter-webmvc-ui` 3.2.0 |
| `config/ApiVersionConfig.java` | Version from path segment 1, only for `/api/...`; supported versions: 1 |
| `config/OpenApiConfig.java` | API info, and an `OpenApiCustomizer` that makes the document match the envelope |
| `member/MemberController.java`, `health/HealthController.java` | Mapped to `/api/v{version}/...`; `@ApiResponse(responseCode = "201")` on create |
| `application.yaml` | `springdoc.default-produces-media-type: application/json` |
| `lesson09/ApiVersioningTest.java` | v1 served, v2 rejected, Swagger not versioned |
| `lesson09/PathSegmentTrapTest.java` | A controller outside `/api`, with the property and with the predicate |
| `lesson09/ApiDocsMatchTheWireTest.java` | `/v3/api-docs` checked against a real response |

Swagger UI: `http://localhost:8080/swagger-ui/index.html` (run with `--spring.profiles.active=dev`).

## API versioning

Spring Framework 7 can resolve a version from a header, a query parameter, a media type parameter or a path segment, and match it against mappings. Here the version is in the path: in `/api/v1/members` segment 0 is `api` and segment 1 is `v1`. `SemanticApiVersionParser` skips the non-digits, so `v1` and `v1.0` are both version 1.0.0.

| Request | Answer |
|---|---|
| `/api/v1/members` | 200 |
| `/api/v2/members` | 400, `InvalidApiVersionException`, code 1001 |
| `/api/members` | 404 (no mapping) |

### The property applies to every path

The shortest setup is `spring.mvc.apiversion.use.path-segment=1`. It reads segment 1 of every request path. With it, the test controllers at `/lesson07/money` and `/lesson07/big-decimal` answered 400 `Invalid API version: 'money'`, and `PathSegmentTrapTest` shows the same for `/webhooks/notes`. The `PathApiVersionResolver` Javadoc says it "never returns null".

`/v3/api-docs` and `/swagger-ui/index.html` kept working with the property. I haven't looked into why.

Spring 7.0.6 added `usePathSegment(int, Predicate<RequestPath>)`, which Boot's properties don't expose:

```java
configurer.usePathSegment(1, path -> path.pathWithinApplication().value().startsWith("/api/"))
		.setVersionRequired(false)
		.addSupportedVersions("1");
```

`setVersionRequired(false)` is there so a path without a version is accepted. I didn't test what happens without it.

## What springdoc generated

Before the customizer, `/v3/api-docs` said:

- `GET /api/v{version}/members` returns an array of `MemberResponse`. The wire says `{"data":[...],"isSuccess":true,"error":null}`: the envelope is added by `ApiResponseWrapper` at runtime, and springdoc only reads method signatures.
- `POST` returns `200`. It returns `201` through `ResponseEntity.created(...)`, which springdoc can't see.
- No error responses at all.
- `{version}` in every path, but no `version` parameter. OpenAPI requires every path template variable to be declared.
- Content type `*/*`.

## The fixes

- `@ApiResponse(responseCode = "201")` on `create`.
- `springdoc.default-produces-media-type: application/json`.
- `OpenApiCustomizer` in `OpenApiConfig`:
  - wraps every 2xx schema in `{data, isSuccess, error}`;
  - adds an `ApiError` schema (`code`, `message`, `fields`);
  - adds a 400 response to every operation, and a 404 to every path with `{uuid}`;
  - declares `version` as a path parameter with the single value `1`.

`ApiDocsMatchTheWireTest` reads `/v3/api-docs` and checks the documented body against a real `GET /api/v1/members`.

## Limits

- The 404 rule ("every path with `{uuid}`") is a naming convention of this project, not something Spring knows.
- The bearer security scheme comes with authentication in Part 4.
- Only version 1 exists. A real v2 would use `@GetMapping(version = "2")` on the methods that change.
