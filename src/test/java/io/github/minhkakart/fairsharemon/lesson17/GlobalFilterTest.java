package io.github.minhkakart.fairsharemon.lesson17;

import java.util.List;
import java.util.function.Consumer;

import io.github.minhkakart.elsewhere.lesson17.Filtered.ExpenseWithRestrictedPayer;
import io.github.minhkakart.elsewhere.lesson17.Filtered.ExpenseWithSoftPayer;
import io.github.minhkakart.elsewhere.lesson17.Filtered.RestrictedMember;
import io.github.minhkakart.elsewhere.lesson17.Filtered.SoftMember;
import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.expense.Expense;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.testsupport.Ledger;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityNotFoundException;
import org.hibernate.jpa.HibernatePersistenceConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * An expense paid by a member who is then soft-deleted. First read through mappings where soft
 * delete is a global filter (Hibernate's @SQLRestriction and @SoftDelete), each in its own
 * EntityManagerFactory; then through the application, where it is an explicit column.
 * Committed data, deleted afterwards.
 */
@IntegrationTest
@AutoConfigureMockMvc
class GlobalFilterTest {

	@Autowired
	JdbcConnectionDetails database;

	@Autowired
	MemberRepository members;

	@Autowired
	CategoryRepository categories;

	@Autowired
	TagRepository tags;

	@Autowired
	ExpenseRepository expenses;

	@Autowired
	CurrentUser currentUser;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MockMvcTester mvc;

	private Ledger ledger;

	private Expense expense;

	@BeforeEach
	void anExpenseWhosePayerIsDeleted() {
		ledger = new Ledger(currentUser.id(), members, categories, tags, expenses).withExpenses(1);
		expense = ledger.expenses.getFirst();
		jdbc.update("UPDATE members SET is_deleted = 1 WHERE id = ?", expense.getPayer().getId());
	}

	@AfterEach
	void deleteIt() {
		ledger.delete(jdbc);
	}

	private void withOnly(List<Class<?>> entities, Consumer<EntityManager> work) {
		HibernatePersistenceConfiguration config = new HibernatePersistenceConfiguration("lesson17")
				.jdbcUrl(database.getJdbcUrl())
				.jdbcCredentials(database.getUsername(), database.getPassword());
		entities.forEach(config::managedClass);
		try (EntityManagerFactory factory = config.createEntityManagerFactory();
				EntityManager entityManager = factory.createEntityManager()) {
			work.accept(entityManager);
		}
	}

	@Nested
	class WithSqlRestriction {

		private final List<Class<?>> entities = List.of(RestrictedMember.class, ExpenseWithRestrictedPayer.class);

		@Test
		void theLazyPayerThrowsWhenTouched() {
			withOnly(entities, em -> {
				ExpenseWithRestrictedPayer loaded = em.find(ExpenseWithRestrictedPayer.class, expense.getId());
				assertThatExceptionOfType(EntityNotFoundException.class)
						.isThrownBy(() -> loaded.getPayer().getName())
						.withMessageContaining("No row with the given identifier exists");
			});
		}

		@Test
		void aJoinFetchGivesNoPayer() {
			withOnly(entities, em -> assertThat(em.createQuery(
					"select e from ExpenseWithRestrictedPayer e left join fetch e.payer where e.id = :id",
					ExpenseWithRestrictedPayer.class).setParameter("id", expense.getId()).getSingleResult().getPayer())
					.isNull());
		}

		@Test
		void aQueryThatJoinsThePayerLosesTheExpense() {
			// "Expenses with their payer": an inner join, and the filter is on the joined table.
			withOnly(entities, em -> assertThat(em.createQuery(
					"select e.name from ExpenseWithRestrictedPayer e join e.payer p where e.id = :id", String.class)
					.setParameter("id", expense.getId()).getResultList()).isEmpty());
		}

	}

	@Nested
	class WithSoftDelete {

		private final List<Class<?>> entities = List.of(SoftMember.class, ExpenseWithSoftPayer.class);

		@Test
		void thePayerIsNull() {
			withOnly(entities, em -> assertThat(
					em.find(ExpenseWithSoftPayer.class, expense.getId()).getPayer()).isNull());
		}

	}

	@Nested
	class InTheApplication {

		@Test
		void theOldExpenseStillShowsItsPayerMarkedDeleted() {
			var json = assertThat(mvc.get().uri("/api/v1/expenses/{uuid}", expense.getUuid())).hasStatusOk().bodyJson();
			json.extractingPath("$.data.payer.name").isEqualTo(expense.getPayer().getName());
			json.extractingPath("$.data.payer.isDeleted").isEqualTo(true);
		}

		@Test
		void andTheListStillHasTheExpense() {
			assertThat(mvc.get().uri("/api/v1/expenses?categoryUuid={c}", expense.getCategory().getUuid()))
					.hasStatusOk()
					.bodyJson().extractingPath("$.data[*].uuid").asArray().containsExactly(expense.getUuid());
		}

	}

}
