package io.github.minhkakart.fairsharemon.lesson14;

import java.time.Instant;

import io.github.minhkakart.fairsharemon.category.Category;
import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.expense.Expense;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.money.Money;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.testsupport.Ledger;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import io.github.minhkakart.fairsharemon.user.User;
import io.github.minhkakart.fairsharemon.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** GET /api/v1/expenses and /{uuid}: the JSON the frontend reads. Rolled back after each test. */
@IntegrationTest
@AutoConfigureMockMvc
@Transactional
class ExpenseApiTest {

	@Autowired
	MockMvcTester mvc;

	@Autowired
	MemberRepository members;

	@Autowired
	CategoryRepository categories;

	@Autowired
	TagRepository tags;

	@Autowired
	ExpenseRepository expenses;

	@Autowired
	UserRepository users;

	@Autowired
	CurrentUser currentUser;

	@Autowired
	EntityManager entityManager;

	private Ledger ledger;

	@BeforeEach
	void seed() {
		ledger = new Ledger(currentUser.id(), members, categories, tags, expenses).withExpenses(3);
		entityManager.flush();
		entityManager.clear();
	}

	@Test
	void theListIsNewestFirstWithTotalsAndTagNames() {
		Expense newest = ledger.expenses.getLast();

		var json = assertThat(mvc.get().uri("/api/v1/expenses")).hasStatusOk().bodyJson();
		json.extractingPath("$.data[0].uuid").isEqualTo(newest.getUuid());
		json.extractingPath("$.data[0].total").isEqualTo(60000); // 10 000 + 20 000 + 30 000
		json.extractingPath("$.data[0].shareCount").isEqualTo(3);
		json.extractingPath("$.data[0].tagNames").asArray().hasSize(2);
		json.extractingPath("$.data[0].payer.name").isEqualTo(newest.getPayer().getName());
		json.extractingPath("$.data[0].category.color").asString().startsWith("#");
		json.extractingPath("$.data[0].eventUuid").isNull();
	}

	@Test
	void oneExpenseHasItsSharesWithTheirMembers() {
		Expense first = ledger.expenses.getFirst();

		var json = assertThat(mvc.get().uri("/api/v1/expenses/{uuid}", first.getUuid())).hasStatusOk().bodyJson();
		json.extractingPath("$.data.shares").asArray().hasSize(3);
		json.extractingPath("$.data.shares[0].member.name").isEqualTo(ledger.members.getFirst().getName());
		json.extractingPath("$.data.shares[0].amount").isEqualTo(10000);
		json.extractingPath("$.data.shares[0].isSettled").isEqualTo(false);
		json.extractingPath("$.data.tags[*].name").asArray().hasSize(2);
	}

	@Test
	void anUnknownExpenseIs404WithCode6000() {
		assertThat(mvc.get().uri("/api/v1/expenses/{uuid}", "no-such-expense"))
				.hasStatus(HttpStatus.NOT_FOUND)
				.bodyJson().extractingPath("$.error.code").isEqualTo(6000);
	}

	@Test
	void anotherUsersExpenseIs404Too() {
		User other = users.save(new User("l14-" + System.nanoTime() % 1_000_000_000, "!", Instant.now()));
		Member payer = members.save(new Member(other.getId(), "Them", true, Instant.now()));
		Category category = categories.save(new Category(other.getId(), "Theirs", "#000000", true, Instant.now()));
		Expense theirs = new Expense(other.getId(), "Not yours", Instant.now(), payer, category, Instant.now());
		theirs.addShare(payer, Money.of(1000), Instant.now());
		expenses.save(theirs);

		assertThat(mvc.get().uri("/api/v1/expenses/{uuid}", theirs.getUuid())).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void insideATestTransactionLazyLoadingAlwaysWorks() {
		// The test's transaction keeps the persistence context open, so this does not throw here,
		// though it does in LazyLoadingTest. A reason to keep the lazy tests out of @Transactional.
		Expense expense = expenses.findByUserIdOrderByExpenseTimeDesc(currentUser.id()).getFirst();
		assertThat(expense.getShares()).hasSize(3);
	}

}
