# Lesson 06: Your first REST controller

Tag: `lesson-06`

This lesson adds the first real endpoints: list, read, add and rename the members of a ledger. Members are kept in memory until the database arrives in Part 3. The lesson is mostly about status codes, and which ones Spring picks when you don't pick them yourself.

## What's in the tag

| File | What it is |
|---|---|
| `member/Member.java` | The member itself, an immutable record |
| `member/InMemoryMemberRepository.java` | A `ConcurrentHashMap` behind a `@Repository`. The bean is a singleton shared by all request threads (lesson 03), so the map has to be concurrent |
| `member/MemberService.java` | List, get, create, rename. An unknown uuid gives an empty `Optional`; `createdAt` comes from the `Clock` bean |
| `member/MemberController.java` | `GET /api/v1/members`, `GET /api/v1/members/{uuid}`, `POST /api/v1/members`, `PUT /api/v1/members/{uuid}` |
| `member/MemberResponse.java`, `CreateMemberRequest.java`, `UpdateMemberRequest.java` | Records used as DTOs |
| `lesson06/MemberApiTest.java` | The API over HTTP (MockMvc) inside the full application context |
| `lesson06/StatusCodeTrapsTest.java` | The first version of the controller, and the status codes it produced |

Run everything with `./mvnw test`.

## The endpoints

| Request | Answer |
|---|---|
| `GET /api/v1/members?includeDeleted=false` | `200` and a JSON array; the owner's own member first, then by name. `includeDeleted` is optional |
| `GET /api/v1/members/{uuid}` | `200` and the member, or `404` with no body |
| `POST /api/v1/members` with `{"name":"Lan"}` | `201 Created`, a `Location` header and the new member |
| `PUT /api/v1/members/{uuid}` with `{"name":"..."}` | `200` and the renamed member, or `404` |

A member looks like this:

```json
{"uuid":"02271d8e-...","name":"Lan","isOwnerRepresentative":false,"isDeleted":false,"createdAt":"2026-11-13T15:17:44.776802400Z"}
```

## Records as DTOs

`@RestController` is `@Controller` plus `@ResponseBody`: whatever a method returns is written to the response body by Jackson. With records, the component names are the JSON field names:

```java
public record MemberResponse(String uuid, String name, boolean isOwnerRepresentative,
		boolean isDeleted, Instant createdAt) { ... }
```

So renaming a record component is a breaking change for the frontend. `Member` (what the app stores) and `MemberResponse` (what the API shows) are separate records, so the stored model can change without touching the contract. The mapping is one static method, `MemberResponse.from(member)`.

## What Spring answers when you don't choose

My first `GET /{uuid}` returned the member straight from the map. `StatusCodeTrapsTest` keeps that version:

| The method returns | Status | Body |
|---|---|---|
| `null` (unknown uuid) | `200` | empty |
| `Optional.empty()` | `200` | `null` (the four characters) |
| `ResponseEntity.of(Optional.empty())` | `404` | empty |

One rule of this app is that another user's data must look like it doesn't exist: 404, not 403, and never 200. So every endpoint that takes a uuid ends in `ResponseEntity.of(...)`, which turns an empty `Optional` into 404.

`POST` uses `ResponseEntity.created(uri).body(...)` for `201 Created` with a `Location` header.

## A required boolean

```java
@GetMapping
public List<MemberResponse> list(@RequestParam boolean includeDeleted) { ... }
```

`@RequestParam` is required by default, so `GET /api/v1/members` without `includeDeleted` is a `400`. The controller now uses `@RequestParam(defaultValue = "false")`. The test `aPlainBooleanRequestParamIsRequired` shows the 400.

## Limits

- The 404 has no body, so a client can't tell "no such member" from "wrong URL". Lesson 08 adds one envelope and error codes for every response, and the 404s will move into it.
- There is no validation yet: an empty or 500-character name is accepted. Lesson 07.
- There are no users yet, so there is one ledger. The "owner first" ordering is there, but nothing creates an owner member until registration exists.
- uuids are random (version 4). Time-ordered ids come with the database.
- No delete yet: deleting a member is a soft delete, and it arrives with the database.
