package io.github.minhkakart.fairsharemon.lesson11;

import java.util.ArrayList;
import java.util.List;

import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.member.MemberService;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What reaches the database when an entity changes. Each test commits for real (no test
 * transaction), reads the row back with plain JDBC, and counts the UPDATE statements Hibernate
 * sent. The rows it creates are deleted afterwards.
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
class DirtyCheckingTest {

	@Autowired
	MemberService service;

	@Autowired
	MemberRepository repository;

	@Autowired
	CurrentUser currentUser;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Autowired
	EntityManagerFactory entityManagerFactory;

	private TransactionTemplate tx;

	private Statistics statistics;

	private final List<String> created = new ArrayList<>();

	@BeforeEach
	void setUp() {
		tx = new TransactionTemplate(transactionManager);
		statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
	}

	@AfterEach
	void deleteWhatThisTestCreated() {
		created.forEach(uuid -> jdbc.update("DELETE FROM members WHERE uuid = ?", uuid));
	}

	private String newMember(String name) {
		String uuid = service.create(name).getUuid();
		created.add(uuid);
		statistics.clear();
		return uuid;
	}

	private String nameInDatabase(String uuid) {
		return jdbc.queryForObject("SELECT name FROM members WHERE uuid = ?", String.class, uuid);
	}

	private Member load(String uuid) {
		return repository.findByUuidAndUserId(uuid, currentUser.id()).orElseThrow();
	}

	@Test
	void theServiceRenamesWithoutCallingSave() {
		String uuid = newMember("Lan");

		service.rename(uuid, "Lan N.");

		assertThat(nameInDatabase(uuid)).isEqualTo("Lan N.");
		assertThat(statistics.getEntityUpdateCount()).isEqualTo(1);
	}

	@Test
	void insideATransactionAChangedEntityIsWrittenAtCommit() {
		String uuid = newMember("Huy");

		tx.executeWithoutResult(status -> load(uuid).rename("Huy T."));

		assertThat(nameInDatabase(uuid)).isEqualTo("Huy T.");
	}

	/** MemberService.rename as it would be without @Transactional. */
	private Member renameWithoutTransaction(String uuid, String newName) {
		Member member = load(uuid);
		member.rename(newName);
		return member;
	}

	@Test
	void withoutATransactionTheSameCodeLosesTheChange() {
		String uuid = newMember("Anh");

		// The repository call runs in its own short transaction. When it returns, the persistence
		// context is closed and the entity is detached: nobody is watching it any more.
		Member detached = renameWithoutTransaction(uuid, "Anh K.");

		assertThat(detached.getName()).isEqualTo("Anh K.");
		assertThat(nameInDatabase(uuid)).isEqualTo("Anh");
		assertThat(statistics.getEntityUpdateCount()).isZero();
	}

	@Test
	void aDetachedEntityNeedsSaveWhichMergesIt() {
		String uuid = newMember("Binh");

		Member detached = load(uuid);
		detached.rename("Binh P.");
		Member merged = repository.save(detached);

		assertThat(nameInDatabase(uuid)).isEqualTo("Binh P.");
		// save() on an entity that already has an id calls merge(): it loads the row again and
		// returns that copy, not the object you passed in.
		assertThat(merged).isNotSameAs(detached);
	}

	@Test
	void callingSaveOnAManagedEntityAddsNothing() {
		String uuid = newMember("Chi");

		tx.executeWithoutResult(status -> {
			Member member = load(uuid);
			member.rename("Chi D.");
			assertThat(repository.save(member)).isSameAs(member);
		});

		assertThat(nameInDatabase(uuid)).isEqualTo("Chi D.");
		assertThat(statistics.getEntityUpdateCount()).isEqualTo(1);
	}

	@Test
	void settingTheSameValueWritesNothing() {
		String uuid = newMember("Dung");

		tx.executeWithoutResult(status -> load(uuid).rename("Dung"));

		assertThat(statistics.getEntityUpdateCount()).isZero();
	}

	@Test
	void oneTransactionHandsOutOneObjectPerRow() {
		String uuid = newMember("Giang");

		tx.executeWithoutResult(status -> {
			Member first = load(uuid);
			Member second = repository.findById(first.getId()).orElseThrow();
			assertThat(second).isSameAs(first);
		});
	}

}
