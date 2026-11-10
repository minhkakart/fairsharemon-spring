# Lesson 05: Config, profiles and secrets

Tag: `lesson-05`

This lesson moves the app's settings into one validated record, adds profiles, and finds out what happens to a secret that is not set.

## What's in the tag

| File | What it is |
|---|---|
| `config/AppProperties.java` | The `app.*` settings as a record: business zone, allowed origins, free-tier limits, bank-callback key and prefix |
| `application.yaml` | Defaults. The bank-callback `api-key` is deliberately absent |
| `application-dev.yaml`, `application-prod.yaml` | Profile overrides: local frontend origin, a fake key and debug logging for dev; graceful shutdown for prod |
| `src/test/resources/application-test.yaml` | A fake key for tests |
| `time/TimeConfig.java`, `time/BusinessCalendar.java` | The Hanoi zone is no longer a constant: it comes from `app.business-zone` |
| `lesson05/FailFastConfigTest.java` | Loads the real yaml files and shows what starts and what is refused |

Run everything with `./mvnw test`. Tests that start the whole application use `@ActiveProfiles("test")`; to run the app from the IDE, use `--spring.profiles.active=dev`.

## Where settings come from

Boot reads `application.yaml`, then `application-<profile>.yaml` for each active profile, and environment variables and command-line arguments can add or override values. Relaxed binding lets `app.bank-callbacks.api-key` be given as `APP_BANKCALLBACKS_APIKEY` in the environment.

I bind the `app.*` prefix into a record:

```java
@ConfigurationProperties("app")
@Validated
public record AppProperties(
		@NotNull ZoneId businessZone,
		List<String> allowedOrigins,
		@Valid @NotNull FreeTier freeTier,
		@Valid @NotNull BankCallbacks bankCallbacks) { ... }
```

`@ConfigurationPropertiesScan` on the main class registers it. Nested records need `@Valid` or their constraints are skipped.

## What it refuses

If a value can't be bound or fails validation, the context doesn't start. `FailFastConfigTest` checks:

- `app.business-zone=Asia/Hanoi` fails with `Unknown time-zone ID: Asia/Hanoi` (the real ID is `Asia/Ho_Chi_Minh`).
- `app.free-tier.max-members=0` fails with `must be greater than 0`.
- A missing secret fails with `Property: app.bankCallbacks.apiKey / Value: "null" / Reason: must not be blank`. Run as a jar without the variable, the process exits with code 1.

## The trap: an unset `${...}` is not an error

My first version of `application.yaml` said:

```yaml
bank-callbacks:
  api-key: ${BANK_CALLBACK_API_KEY}
```

with no default, expecting a missing variable to stop the app. It didn't. The app started and the bound value was the text `${BANK_CALLBACK_API_KEY}` itself. That string is not blank, so `@NotBlank` passed. The test `anUnresolvedPlaceholderIsBoundAsLiteralTextAndPassesValidation` pins this down, and running `java -jar ... --app.bank-callbacks.api-key=${NOPE}` starts normally.

I checked this for `@ConfigurationProperties` binding only, not for `@Value`.

**What I do instead:** leave the key out of the base yaml. `dev` and `test` profile files carry fake keys that are fine to commit. Anywhere else the value has to come from:

- the environment: `APP_BANKCALLBACKS_APIKEY=...`, or
- a secrets directory with one file per property, using `spring.config.import=configtree:/run/secrets/` (a file named `app.bank-callbacks.api-key` holds the value; `aSecretsFileFromTheConfigTreeFillsTheSecret` shows it).

Without either, the jar refuses to start and says which property is missing.

## Limits

- Validation only knows "not blank". A wrong real key starts fine.
- Fake keys in `application-dev.yaml` are acceptable only because they are fake. Real secrets never go into a committed file.
- There's no `spring.profiles.default`: forgetting the profile in production must not silently pick the dev key.

## Not used yet

- `allowed-origins` is bound but nothing reads it; CORS arrives in lesson 19.
- The free-tier limits are enforced in lesson 26.
- The bank-callback key is used by the webhook in lesson 33.
