package io.github.minhkakart.fairsharemon.lesson13;

import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.testsupport.SharedMariaDb;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Two test classes whose properties differ, so Spring builds two application contexts. Both
 * connect to the same container: it belongs to a static field, not to either context.
 */
class SharedContainerTest {

	@Nested
	@IntegrationTest(properties = "lesson13.context=one")
	class FirstContext {

		@Autowired
		JdbcConnectionDetails database;

		@Test
		void usesTheSharedContainer() {
			assertThat(database.getJdbcUrl()).isEqualTo(SharedMariaDb.MARIADB.getJdbcUrl());
		}

	}

	@Nested
	@IntegrationTest(properties = "lesson13.context=two")
	class SecondContext {

		@Autowired
		JdbcConnectionDetails database;

		@Test
		void usesTheSameContainerFromAnotherContext() {
			assertThat(database.getJdbcUrl()).isEqualTo(SharedMariaDb.MARIADB.getJdbcUrl());
		}

	}

}
