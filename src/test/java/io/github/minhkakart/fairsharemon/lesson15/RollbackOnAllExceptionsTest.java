package io.github.minhkakart.fairsharemon.lesson15;

import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.lesson15.Traps.ReceiptImport;
import io.github.minhkakart.fairsharemon.lesson15.Traps.ReceiptUnreadableException;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.testsupport.Ledger;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.RollbackOn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Spring Framework 6.2 added a switch for the whole application: roll back on every exception,
 * checked ones included. Declaring @EnableTransactionManagement makes Spring Boot's own
 * transaction setup step aside, so this context uses the switch and the rest of the tests don't.
 */
@IntegrationTest
@Import({ Traps.class, RollbackOnAllExceptionsTest.AllExceptions.class })
class RollbackOnAllExceptionsTest {

	@TestConfiguration(proxyBeanMethods = false)
	@EnableTransactionManagement(proxyTargetClass = true, rollbackOn = RollbackOn.ALL_EXCEPTIONS)
	static class AllExceptions {

	}

	@Autowired
	ReceiptImport receiptImport;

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

	private Ledger ledger;

	private final String expenseName = "Receipt " + System.nanoTime();

	@BeforeEach
	void setUp() {
		ledger = new Ledger(currentUser.id(), members, categories, tags, expenses);
	}

	@AfterEach
	void tearDown() {
		jdbc.update("DELETE FROM expenses WHERE name = ?", expenseName);
		ledger.delete(jdbc);
	}

	@Test
	void theSameCheckedExceptionNowRollsBack() {
		assertThatExceptionOfType(ReceiptUnreadableException.class).isThrownBy(() -> receiptImport
				.importChecked(expenseName, ledger.members.getFirst(), ledger.categories.getFirst()));

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM expenses WHERE name = ?", Integer.class, expenseName))
				.isZero();
	}

}
