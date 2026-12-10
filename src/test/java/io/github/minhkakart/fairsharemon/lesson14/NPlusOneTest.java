package io.github.minhkakart.fairsharemon.lesson14;

import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.expense.ExpenseFilter;
import io.github.minhkakart.fairsharemon.expense.ExpenseQueryService;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.expense.ExpenseSummaryResponse;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.testsupport.Ledger;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * How many SQL statements the expense list costs, for 5 and for 20 expenses. Each test builds its
 * data, flushes it and empties the persistence context, so every read below goes to the database.
 * Rolled back afterwards.
 */
class NPlusOneTest {

	abstract static class Counting {

		@Autowired
		MemberRepository members;

		@Autowired
		CategoryRepository categories;

		@Autowired
		TagRepository tags;

		@Autowired
		ExpenseRepository expenses;

		@Autowired
		ExpenseQueryService queries;

		@Autowired
		CurrentUser currentUser;

		@Autowired
		EntityManager entityManager;

		@Autowired
		EntityManagerFactory entityManagerFactory;

		void seed(int n) {
			new Ledger(currentUser.id(), members, categories, tags, expenses).withExpenses(n);
			entityManager.flush();
			entityManager.clear();
		}

		long statementsFor(Runnable work) {
			Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
			statistics.clear();
			work.run();
			return statistics.getPrepareStatementCount();
		}

		/** The first version: a plain finder, then map every expense. */
		void naiveList() {
			expenses.findByUserIdOrderByExpenseTimeDesc(currentUser.id()).stream()
					.map(ExpenseSummaryResponse::from)
					.toList();
		}

	}

	@Nested
	@IntegrationTest(properties = {
			"spring.jpa.properties.hibernate.generate_statistics=true",
			"spring.jpa.properties.hibernate.default_batch_fetch_size=1" })
	@Transactional
	class WithoutBatchFetching extends Counting {

		@Test
		void fiveExpenses() {
			seed(5);
			assertThat(statementsFor(this::naiveList)).isEqualTo(1 + 2 + 4 + 5 + 5);
		}

		@Test
		void twentyExpenses() {
			seed(20);
			// 1 list + 2 categories + 4 payers + 20 share lists + 20 tag sets. Shares' members are
			// the same 4 people, already in the persistence context after the payers.
			assertThat(statementsFor(this::naiveList)).isEqualTo(1 + 2 + 4 + 20 + 20);
		}

	}

	@Nested
	@IntegrationTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
	@Transactional
	class TheFix extends Counting {

		@Test
		void fiveExpenses() {
			seed(5);
			assertThat(statementsFor(() -> queries.list(ExpenseFilter.NONE))).isEqualTo(3);
		}

		@Test
		void twentyExpenses() {
			seed(20);
			// The same 3 for any number up to the batch size: the expenses joined with payer and
			// category, then shares for all of them, then tags for all of them.
			assertThat(statementsFor(() -> queries.list(ExpenseFilter.NONE))).isEqualTo(3);
		}

	}

}
