# Lesson 04: Spring Boot's auto-configuration is just `@ConditionalOnMissingBean`

Tag: `lesson-04`

This lesson looks at where Spring Boot's "magic" comes from, using the JSON mapper as the example. It adds a Jackson module that writes `Money` as a plain number, and a test that shows what happens when you define a `JsonMapper` of your own.

## What's in the tag

| File | What it is |
|---|---|
| `json/MoneyJsonModule.java` | A Jackson `SimpleModule` bean: `Money` is written as `50000` and read back from a number |
| `json/MoneyJsonModuleTest.java` | Round-trips `Money` through the `JsonMapper` of the full application context |
| `lesson04/BootBacksOffTest.java` | Shows Boot's mapper applying a property and a module, then backing off when you define your own |

Run everything with `./mvnw test`.

## Auto-configuration is a configuration class with conditions

`@SpringBootApplication` includes `@EnableAutoConfiguration`. It loads every auto-configuration class listed by the jars on the classpath. Each one is an ordinary `@Configuration` class; what makes it "magic" is the conditions on it:

- `@ConditionalOnClass`: only if a library is on the classpath (no Gson jar, no Gson configuration).
- `@ConditionalOnMissingBean`: only if the application doesn't already define a bean of that type.
- `@ConditionalOnProperty`: only if a property has a given value.

For Jackson, Boot 4 declares (simplified from `JacksonAutoConfiguration`):

```java
@Bean
@ConditionalOnMissingBean
JsonMapper jacksonJsonMapper(JsonMapper.Builder builder) { return builder.build(); }
```

Boot 4 ships Jackson 3, so the bean is `tools.jackson.databind.json.JsonMapper`, not `ObjectMapper`.

## Seeing the decisions: the conditions report

```sh
java -jar target/fairsharemon-spring-0.0.1-SNAPSHOT.jar --debug
```

prints "CONDITIONS EVALUATION REPORT" with Positive matches, Negative matches and Exclusions. In this project at lesson 04 (before the module was added) there were 57 positive matches when run from the IDE (52 from the packaged jar, which has no DevTools), 34 of which use `@ConditionalOnMissingBean` (32 for the jar). Entries look like:

```
JacksonAutoConfiguration#jacksonJsonMapper matched:
   - @ConditionalOnMissingBean (types: tools.jackson.databind.json.JsonMapper; SearchStrategy: all) did not find any beans (OnBeanCondition)
```

The report is also a bean (`ConditionEvaluationReport`), which is how the test reads it.

## What `BootBacksOffTest` shows

The test starts a context with only `JacksonAutoConfiguration`, our `MoneyJsonModule` and `spring.jackson.default-property-inclusion=non_null`.

| Context | `ExpenseLine(null, Money.of(50_000))` becomes |
|---|---|
| Boot's own `JsonMapper` | `{"price":50000}` |
| Plus `@Bean JsonMapper` that we define | `{"note":null,"price":{"amount":50000}}` |

With our own mapper, the context still starts and nothing is logged as a problem. Boot's `jacksonJsonMapper` bean is never created, so the property and the module have nothing to apply to. The conditions report records why: `@ConditionalOnMissingBean (...) found beans of type '...JsonMapper' jsonMapper`.

**The rule I'm following: customize, don't replace.** These keep Boot's mapper and add to it:

- a `JsonMapperBuilderCustomizer` bean (the fourth test),
- a `JacksonModule` bean such as `MoneyJsonModule`,
- `spring.jackson.*` properties.

Define the whole `JsonMapper` only when you want to own everything it does.

## Why the user's bean wins, and a limit

`@ConditionalOnMissingBean` only sees the bean definitions processed so far. Boot processes auto-configurations after the application's own `@Configuration` classes, so by then your bean already exists and Boot's backs off. The Javadoc is explicit: "it is strongly recommended to use this condition on auto-configuration classes only". On a normal `@Configuration` the result depends on processing order, so I won't use it on my own beans.

## A wrong assumption I dropped

I expected a plain mapper to start rejecting JSON with unknown fields, as the Boot 3 defaults would have hidden. It doesn't: in Jackson 3, `FAIL_ON_UNKNOWN_PROPERTIES` is off by default (`JsonMapper.builder().build().isEnabled(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)` is `false`), so the lesson only claims what the test reproduces.

## Not used yet

- `spring.autoconfigure.exclude` / `@SpringBootApplication(exclude = ...)` remove a specific auto-configuration.
- `DataSource` and JPA are auto-configured the same way once their starters are on the classpath. They arrive in lesson 11, and the conditions report will show them.
