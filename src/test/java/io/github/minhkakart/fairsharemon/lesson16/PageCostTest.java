package io.github.minhkakart.fairsharemon.lesson16;

import io.github.minhkakart.fairsharemon.api.PagedResult;
import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.expense.ExpenseFilter;
import io.github.minhkakart.fairsharemon.expense.ExpenseQueryService;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.expense.ExpenseSummaryResponse;
import io.github.minhkakart.fairsharemon.expense.PageQuery;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.testsupport.Ledger;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** The SQL statements one page costs, filters included. Rolled back afterwards. */
@IntegrationTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional
class PageCostTest {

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

	@Test
	void aFilteredPageIsFourStatements() {
		Ledger ledger = new Ledger(currentUser.id(), members, categories, tags, expenses).withExpenses(30);
		entityManager.flush();
		entityManager.clear();
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.clear();

		PagedResult<ExpenseSummaryResponse> page = queries.page(
				new ExpenseFilter(null, null, null, ledger.tags.get(0).getUuid(), null, null, null), new PageQuery(2, 5, null));

		assertThat(page.items()).hasSize(5);
		assertThat(page.totalCount()).isEqualTo(20); // tag 0 is on 2 expenses out of every 3
		// The page (payer and category joined), COUNT(*), shares in one batch, tags in one batch.
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(4);
	}

}
