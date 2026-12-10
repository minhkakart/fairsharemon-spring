package io.github.minhkakart.fairsharemon.testsupport;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;
import org.springframework.core.annotation.AliasFor;
import org.springframework.test.context.ActiveProfiles;

/**
 * The whole application, the test profile, and the shared MariaDB container. Every test that
 * starts the full context uses this instead of @SpringBootTest.
 *
 * <p>@ImportTestcontainers reads the static container fields of {@link SharedMariaDb}, starts the
 * container once, and turns its @ServiceConnection into the DataSource's URL and credentials.
 * Lesson 13's first try, {@link ContainerPerContext}, started one container per test context.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest
@ActiveProfiles("test")
@ImportTestcontainers(SharedMariaDb.class)
public @interface IntegrationTest {

	@AliasFor(annotation = SpringBootTest.class, attribute = "properties")
	String[] properties() default {};

}
