package io.github.minhkakart.fairsharemon.lesson15;

import java.time.Instant;

import io.github.minhkakart.fairsharemon.category.Category;
import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.expense.Expense;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.expense.Share;
import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.money.Money;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.testsupport.Ledger;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Creating and changing expenses through the API. Rolled back after each test; every request
 * runs inside the test's transaction, so the service's writes are visible to the queries below.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Transactional
class ExpenseWriteApiTest {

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
	CurrentUser currentUser;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	EntityManager entityManager;

	private Ledger ledger;

	private Member lan;

	private Member huy;

	@BeforeEach
	void seed() {
		ledger = new Ledger(currentUser.id(), members, categories, tags, expenses);
		lan = ledger.members.get(0);
		huy = ledger.members.get(1);
	}

	private MvcTestResult post(String uri, String json, Object... vars) {
		return mvc.post().uri(uri, vars).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private MvcTestResult put(String uri, String json, Object... vars) {
		return mvc.put().uri(uri, vars).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private int expensesNamed(String name) {
		entityManager.flush();
		return jdbc.queryForObject("SELECT COUNT(*) FROM expenses WHERE name = ?", Integer.class, name);
	}

	private static String expense(String name, String extra) {
		return """
				{"name": "%s", "expenseTime": "2026-12-10T19:30:00+07:00"%s}""".formatted(name, extra);
	}

	private String shares(String... memberAndAmount) {
		StringBuilder json = new StringBuilder(", \"shares\": [");
		for (int i = 0; i < memberAndAmount.length; i += 2) {
			json.append(i == 0 ? "" : ", ").append("""
					{"memberUuid": "%s", "amount": %s}""".formatted(memberAndAmount[i], memberAndAmount[i + 1]));
		}
		return json.append("]").toString();
	}

	@Test
	void theSmallestExpenseGetsTheOwnerAsPayerTheDefaultCategoryAndTheOwnersShare() {
		MvcTestResult result = post("/api/v1/expenses", expense("Coffee", ""));

		var json = assertThat(result).hasStatus(HttpStatus.CREATED).bodyJson();
		json.extractingPath("$.data.payer.isOwnerRepresentative").isEqualTo(true);
		json.extractingPath("$.data.category.isDefault").isEqualTo(true);
		json.extractingPath("$.data.shares").asArray().hasSize(1);
		json.extractingPath("$.data.shares[0].amount").isEqualTo(0);
		json.extractingPath("$.data.total").isEqualTo(0);
		json.extractingPath("$.data.expenseTime").isEqualTo("2026-12-10T12:30:00Z");
		assertThat(result.getResponse().getHeader("Location")).startsWith("/api/v1/expenses/");
	}

	@Test
	void theOwnersZeroShareIsAddedNextToTheOthers() {
		var json = assertThat(post("/api/v1/expenses",
				expense("Dinner", shares(lan.getUuid(), "150000", huy.getUuid(), "150000"))))
				.hasStatus(HttpStatus.CREATED).bodyJson();

		json.extractingPath("$.data.shares").asArray().hasSize(3);
		json.extractingPath("$.data.shares[2].amount").isEqualTo(0);
		json.extractingPath("$.data.total").isEqualTo(300000);
	}

	@Test
	void oneBadShareAndNothingIsSaved() {
		Member gone = members.save(new Member(currentUser.id(), "Gone " + System.nanoTime(), false, Instant.now()));
		jdbc.update("UPDATE members SET is_deleted = 1 WHERE id = ?", gone.getId());

		assertThat(post("/api/v1/expenses", expense("Half", shares(lan.getUuid(), "100000", gone.getUuid(), "50000"))))
				.hasStatus(HttpStatus.BAD_REQUEST)
				.bodyJson().extractingPath("$.error.code").isEqualTo(7001);
		assertThat(expensesNamed("Half")).isZero();
	}

	@Test
	void everyReferenceIsCheckedAgainstThisLedger() {
		String nobody = "\"019b0000-0000-7000-8000-00000000dead\"";
		assertThat(post("/api/v1/expenses", expense("X", ", \"payerMemberUuid\": " + nobody)))
				.bodyJson().extractingPath("$.error.code").isEqualTo(6001);
		assertThat(post("/api/v1/expenses", expense("X", ", \"categoryUuid\": " + nobody)))
				.bodyJson().extractingPath("$.error.code").isEqualTo(6002);
		assertThat(post("/api/v1/expenses", expense("X", ", \"tagUuids\": [" + nobody + "]")))
				.bodyJson().extractingPath("$.error.code").isEqualTo(6003);
		assertThat(expensesNamed("X")).isZero();
	}

	@Test
	void namingTheOwnerTwiceIsCaughtByTheService() {
		Member owner = members.findByUserIdAndOwnerRepresentativeTrue(currentUser.id()).orElseThrow();
		Category category = ledger.categories.getFirst();

		String body = expense("Owner twice", ", \"categoryUuid\": \"" + category.getUuid() + "\""
				+ shares(owner.getUuid(), "1000"));
		var json = assertThat(post("/api/v1/expenses", body)).hasStatus(HttpStatus.CREATED).bodyJson();
		json.extractingPath("$.data.shares").asArray().hasSize(1); // named once: no extra 0 share
		json.extractingPath("$.data.shares[0].amount").isEqualTo(1000);
	}

	private Expense savedExpense() {
		Member owner = members.findByUserIdAndOwnerRepresentativeTrue(currentUser.id()).orElseThrow();
		Expense expense = new Expense(currentUser.id(), "Taxi", Ledger.T0, lan, ledger.categories.getFirst(),
				Ledger.T0);
		expense.addShare(owner, Money.ZERO, Ledger.T0);
		expense.addShare(lan, Money.of(80_000), Ledger.T0);
		return expenses.saveAndFlush(expense);
	}

	@Test
	void addAShareThenTheSameMemberAgain() {
		Expense taxi = savedExpense();

		assertThat(post("/api/v1/expenses/{uuid}/shares", """
				{"memberUuid": "%s", "amount": 40000, "note": " half "}""".formatted(huy.getUuid()), taxi.getUuid()))
				.hasStatus(HttpStatus.CREATED)
				.bodyJson().extractingPath("$.data.note").isEqualTo("half");
		assertThat(post("/api/v1/expenses/{uuid}/shares", """
				{"memberUuid": "%s", "amount": 1}""".formatted(huy.getUuid()), taxi.getUuid()))
				.hasStatus(HttpStatus.BAD_REQUEST)
				.bodyJson().extractingPath("$.error.code").isEqualTo(7003);
	}

	@Test
	void theOwnersShareCanChangeItsAmountButNotItsMemberAndCannotBeDeleted() {
		Expense taxi = savedExpense();
		Share ownersShare = taxi.getShares().getFirst();

		assertThat(put("/api/v1/expenses/{uuid}/shares/{share}", """
				{"memberUuid": "%s", "amount": 5000}""".formatted(ownersShare.getMember().getUuid()), taxi.getUuid(),
				ownersShare.getUuid()))
				.hasStatusOk().bodyJson().extractingPath("$.data.amount").isEqualTo(5000);
		assertThat(put("/api/v1/expenses/{uuid}/shares/{share}", """
				{"memberUuid": "%s", "amount": 5000}""".formatted(huy.getUuid()), taxi.getUuid(), ownersShare.getUuid()))
				.bodyJson().extractingPath("$.error.code").isEqualTo(7002);
		assertThat(mvc.delete().uri("/api/v1/expenses/{uuid}/shares/{share}", taxi.getUuid(), ownersShare.getUuid()))
				.bodyJson().extractingPath("$.error.code").isEqualTo(7002);
	}

	@Test
	void deleteAShareThenTheExpense() {
		Expense taxi = savedExpense();
		Share lansShare = taxi.getShares().get(1);

		assertThat(mvc.delete().uri("/api/v1/expenses/{uuid}/shares/{share}", taxi.getUuid(), lansShare.getUuid()))
				.hasStatus(HttpStatus.NO_CONTENT);
		assertThat(mvc.get().uri("/api/v1/expenses/{uuid}", taxi.getUuid()))
				.bodyJson().extractingPath("$.data.shares").asArray().hasSize(1);
		assertThat(mvc.delete().uri("/api/v1/expenses/{uuid}/shares/{share}", taxi.getUuid(), "no-such-share"))
				.bodyJson().extractingPath("$.error.code").isEqualTo(7000);

		assertThat(mvc.delete().uri("/api/v1/expenses/{uuid}", taxi.getUuid())).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(mvc.get().uri("/api/v1/expenses/{uuid}", taxi.getUuid())).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM shares WHERE expense_id = ?", Integer.class,
				taxi.getId())).isZero();
	}

}
