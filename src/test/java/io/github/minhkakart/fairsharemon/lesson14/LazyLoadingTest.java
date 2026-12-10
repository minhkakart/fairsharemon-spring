package io.github.minhkakart.fairsharemon.lesson14;

import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.expense.Expense;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.testsupport.Ledger;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import org.hibernate.LazyInitializationException;
import org.hibernate.proxy.HibernateProxy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Lazy relations after the transaction is over. Not @Transactional on purpose: a test transaction
 * would keep the persistence context open and hide every one of these exceptions. The data is
 * committed in setUp and deleted afterwards.
 */
@IntegrationTest
@AutoConfigureMockMvc
class LazyLoadingTest {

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
	PlatformTransactionManager transactionManager;

	@Autowired
	MockMvcTester mvc;

	private Ledger ledger;

	@BeforeEach
	void commitALedger() {
		ledger = new TransactionTemplate(transactionManager).execute(
				status -> new Ledger(currentUser.id(), members, categories, tags, expenses).withExpenses(2));
	}

	@AfterEach
	void deleteIt() {
		ledger.delete(jdbc);
	}

	private Expense loadedWithThePlainFinder() {
		return expenses.findByUserIdOrderByExpenseTimeDesc(currentUser.id()).getFirst();
	}

	@Test
	void theSharesCannotBeLoadedOnceTheTransactionIsOver() {
		Expense expense = loadedWithThePlainFinder();

		assertThatExceptionOfType(LazyInitializationException.class)
				.isThrownBy(() -> expense.getShares().size());
	}

	@Test
	void thePayerIsAProxyThatKnowsOnlyItsId() {
		Expense expense = loadedWithThePlainFinder();

		assertThat(expense.getPayer()).isInstanceOf(HibernateProxy.class);
		assertThat(expense.getPayer().getId()).isNotNull(); // the id is in the expense row itself
		assertThatExceptionOfType(LazyInitializationException.class)
				.isThrownBy(() -> expense.getPayer().getName());
	}

	@Test
	void withTheEntityGraphThePayerIsAlreadyThere() {
		Expense expense = expenses.findWithPayerAndCategoryByUserIdOrderByExpenseTimeDesc(currentUser.id()).getFirst();

		assertThat(expense.getPayer().getName()).isNotBlank();
		assertThat(expense.getCategory().getName()).isNotBlank();
		// Collections are still lazy: the graph names only payer and category.
		assertThatExceptionOfType(LazyInitializationException.class)
				.isThrownBy(() -> expense.getShares().size());
	}

	@Test
	void theApiMapsInsideTheServiceSoItWorksWithOpenInViewOff() {
		assertThat(mvc.get().uri("/api/v1/expenses"))
				.hasStatusOk()
				.bodyJson().extractingPath("$.data[0].shareCount").isEqualTo(3);
	}

}
