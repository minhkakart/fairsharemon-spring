package io.github.minhkakart.fairsharemon.lesson13;

import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.member.MemberService;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * @Transactional on a test class: each test runs in a transaction that is rolled back at the end,
 * so the database is clean for the next one. The service's own @Transactional joins it. The
 * catch: nothing commits, so Hibernate may never send the SQL you think you are testing.
 */
@IntegrationTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional
class RollbackHidesTheFlushTest {

	@Autowired
	MemberService service;

	@Autowired
	MemberRepository repository;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	EntityManagerFactory entityManagerFactory;

	private Statistics statistics;

	@BeforeEach
	void setUp() {
		statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
	}

	@Test
	void theRenameIsNotSentUntilSomethingFlushes() {
		Member member = service.create("Lan");
		statistics.clear();

		service.rename(member.getUuid(), "Lan N.");

		// The service method returned, but its transaction was the test's, and that hasn't ended.
		assertThat(statistics.getEntityUpdateCount()).isZero();

		// findById answers from the persistence context: same object, no SQL, still no UPDATE.
		assertThat(repository.findById(member.getId()).orElseThrow().getName()).isEqualTo("Lan N.");
		assertThat(statistics.getEntityUpdateCount()).isZero();

		// A query on the members table makes Hibernate flush first (FlushMode.AUTO): now it's sent.
		assertThat(service.get(member.getUuid()).getName()).isEqualTo("Lan N.");
		assertThat(statistics.getEntityUpdateCount()).isEqualTo(1);
	}

	@Test
	void aNameTooLongForTheColumnPassesIfNothingFlushes() {
		Member member = service.create("Lan");

		member.rename("x".repeat(101)); // VARCHAR(100); validation is in the controller, not here

		assertThat(repository.findById(member.getId()).orElseThrow().getName()).hasSize(101); // green, and wrong
	}

	@Test
	void theSameTestWithAQueryFails() {
		Member member = service.create("Lan");
		member.rename("x".repeat(101));

		assertThatExceptionOfType(DataIntegrityViolationException.class)
				.isThrownBy(() -> service.get(member.getUuid()))
				.withMessageContaining("Data too long");
	}

	@Test
	void flushingSendsTheSqlNowAndTheDatabaseSaysNo() {
		Member member = service.create("Lan");
		member.rename("x".repeat(101));

		assertThatExceptionOfType(DataIntegrityViolationException.class)
				.isThrownBy(repository::flush)
				.withMessageContaining("Data too long");
	}

	@Test
	void afterTheTestTheRowIsGone() {
		String uuid = service.create("Temporary").getUuid();
		assertThat(rowsWithUuid(uuid)).isEqualTo(1); // same transaction, so JDBC sees it

		TestTransaction.end(); // what the test framework does after every test: roll back

		assertThat(rowsWithUuid(uuid)).isZero();
	}

	private int rowsWithUuid(String uuid) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM members WHERE uuid = ?", Integer.class, uuid);
	}

}
