package io.github.minhkakart.fairsharemon.lesson17;

import java.time.Instant;

import io.github.minhkakart.fairsharemon.category.Category;
import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * V5: at most one default category per ledger, held by the database. The demo ledger's default
 * is "General". Rolled back after each test.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Transactional
class DefaultCategoryTest {

	@Autowired
	CategoryRepository categories;

	@Autowired
	CurrentUser currentUser;

	@Autowired
	EntityManager entityManager;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MockMvcTester mvc;

	private long generalId;

	private long travelId;

	@BeforeEach
	void aSecondCategory() {
		generalId = categories.findFirstByUserIdAndDefaultCategoryTrueAndDeletedFalse(currentUser.id()).orElseThrow()
				.getId();
		travelId = categories.save(new Category(currentUser.id(), "Travel " + System.nanoTime() % 100_000, "#ED1C24",
				false, Instant.now())).getId();
		entityManager.flush();
		entityManager.clear();
	}

	@Test
	void theDatabaseRefusesASecondDefault() {
		assertThatExceptionOfType(DataIntegrityViolationException.class)
				.isThrownBy(() -> jdbc.update("UPDATE categories SET is_default = 1 WHERE id = ?", travelId))
				.withMessageContaining("ux_categories_one_default");
	}

	@Test
	void andADeletedDefault() {
		assertThatExceptionOfType(DataIntegrityViolationException.class)
				.isThrownBy(() -> jdbc.update("UPDATE categories SET is_deleted = 1 WHERE id = ?", generalId))
				.withMessageContaining("ck_categories_default_not_deleted");
	}

	@Test
	void swappingTheDefaultFailsWhenTheNewOneWasLoadedFirst() {
		Category next = categories.findById(travelId).orElseThrow(); // loaded first
		Category current = categories.findById(generalId).orElseThrow();

		current.unsetDefault(); // written first in the code...
		next.makeDefault();

		// ...but Hibernate sends the UPDATEs in the order the entities were loaded: Travel becomes a
		// default while General still is one.
		assertThatExceptionOfType(DataIntegrityViolationException.class)
				.isThrownBy(categories::flush) // through the repository: Spring translates the exception
				.withMessageContaining("ux_categories_one_default");
	}

	@Test
	void theSameSwapPassesWhenTheOldOneWasLoadedFirst() {
		Category current = categories.findById(generalId).orElseThrow();
		Category next = categories.findById(travelId).orElseThrow();

		current.unsetDefault();
		next.makeDefault();
		entityManager.flush();

		assertThat(jdbc.queryForObject("SELECT id FROM categories WHERE default_user_id = ?", Long.class,
				currentUser.id())).isEqualTo(travelId);
	}

	@Test
	void theServiceLoadsTheNewOneFirstAndFlushesInBetween() {
		String travelUuid = categories.findById(travelId).orElseThrow().getUuid();
		entityManager.clear();

		assertThat(mvc.put().uri("/api/v1/categories/{uuid}/default", travelUuid)).hasStatusOk()
				.bodyJson().extractingPath("$.data.isDefault").isEqualTo(true);
		entityManager.flush();
		assertThat(jdbc.queryForObject("SELECT id FROM categories WHERE default_user_id = ?", Long.class,
				currentUser.id())).isEqualTo(travelId);
	}

}
