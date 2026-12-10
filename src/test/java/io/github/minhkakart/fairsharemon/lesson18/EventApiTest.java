package io.github.minhkakart.fairsharemon.lesson18;

import java.nio.charset.StandardCharsets;

import com.jayway.jsonpath.JsonPath;
import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.expense.Expense;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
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
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The event lifecycle through the API. Two expenses from the ledger fixture: T0 and T0 + 1 h
 * (01/12 12:00 and 13:00 in Hanoi). The event runs the whole of 01/12. Rolled back after each test.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Transactional
class EventApiTest {

	private static final String DECEMBER_1 = """
			{"name": "Trip", "startDate": "2026-12-01T00:00:00+07:00", "endDate": "2026-12-01T23:59:59+07:00"}""";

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
	EntityManager entityManager;

	private Ledger ledger;

	private String eventUuid;

	@BeforeEach
	void anEventWithBothExpenses() throws Exception {
		ledger = new Ledger(currentUser.id(), members, categories, tags, expenses).withExpenses(2);
		eventUuid = uuidOf(send(mvc.post().uri("/api/v1/events"), DECEMBER_1));
		for (Expense expense : ledger.expenses) {
			assertThat(send(mvc.put().uri("/api/v1/expenses/{uuid}/event", expense.getUuid()), """
					{"eventUuid": "%s"}""".formatted(eventUuid))).hasStatusOk();
		}
	}

	private MvcTestResult send(MockMvcTester.MockMvcRequestBuilder request, String json) {
		return request.contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private static String uuidOf(MvcTestResult result) throws Exception {
		return JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.uuid");
	}

	private MvcTestResult close() {
		return mvc.put().uri("/api/v1/events/{uuid}/close", eventUuid).exchange();
	}

	@Test
	void theEventCountsItsExpensesAndTheirShares() {
		var json = assertThat(mvc.get().uri("/api/v1/events/{uuid}", eventUuid)).hasStatusOk().bodyJson();
		json.extractingPath("$.data.expenseCount").isEqualTo(2);
		json.extractingPath("$.data.totalAdvanced").isEqualTo(120000); // 2 x (10 000 + 20 000 + 30 000)
		json.extractingPath("$.data.isClosed").isEqualTo(false);

		assertThat(mvc.get().uri("/api/v1/expenses?eventUuid={e}", eventUuid)).bodyJson()
				.extractingPath("$.data[*].eventUuid").asArray().containsOnly(eventUuid).hasSize(2);
	}

	@Test
	void anExpenseOutsideTheDatesIsRefused() {
		assertThat(send(mvc.post().uri("/api/v1/expenses"), """
				{"name": "Too late", "expenseTime": "2026-12-02T08:00:00+07:00", "eventUuid": "%s"}"""
				.formatted(eventUuid)))
				.hasStatus(HttpStatus.BAD_REQUEST)
				.bodyJson().extractingPath("$.error.code").isEqualTo(9002);
	}

	@Test
	void newDatesMustStillCoverTheExpenses() {
		assertThat(send(mvc.put().uri("/api/v1/events/{uuid}", eventUuid), DECEMBER_1.replace("Trip", "Trip to Hue")))
				.hasStatusOk().bodyJson().extractingPath("$.data.name").isEqualTo("Trip to Hue");
		// 12:30 would leave the 12:00 expense outside.
		assertThat(send(mvc.put().uri("/api/v1/events/{uuid}", eventUuid), """
				{"name": "Trip", "startDate": "2026-12-01T12:30:00+07:00", "endDate": "2026-12-01T23:59:59+07:00"}"""))
				.hasStatus(HttpStatus.BAD_REQUEST)
				.bodyJson().extractingPath("$.error.code").isEqualTo(9003);
	}

	@Test
	void closingIsOneWay() {
		assertThat(close()).hasStatusOk().bodyJson().extractingPath("$.data.isClosed").isEqualTo(true);
		assertThat(close()).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.error.code").isEqualTo(9001);
		assertThat(send(mvc.put().uri("/api/v1/events/{uuid}", eventUuid), DECEMBER_1))
				.bodyJson().extractingPath("$.error.code").isEqualTo(9001);
		assertThat(mvc.delete().uri("/api/v1/events/{uuid}", eventUuid))
				.bodyJson().extractingPath("$.error.code").isEqualTo(9001);
	}

	@Test
	void aClosedEventsExpensesAreReadOnlyExceptTheSettledFlag() {
		Expense expense = ledger.expenses.getFirst();
		String someShare = expense.getShares().get(1).getUuid();
		close();

		assertThat(send(mvc.post().uri("/api/v1/expenses/{uuid}/shares", expense.getUuid()), """
				{"memberUuid": "%s", "amount": 1000}""".formatted(ledger.members.get(3).getUuid())))
				.bodyJson().extractingPath("$.error.code").isEqualTo(9001);
		assertThat(mvc.delete().uri("/api/v1/expenses/{uuid}/shares/{share}", expense.getUuid(), someShare))
				.bodyJson().extractingPath("$.error.code").isEqualTo(9001);
		assertThat(mvc.delete().uri("/api/v1/expenses/{uuid}/event", expense.getUuid()))
				.bodyJson().extractingPath("$.error.code").isEqualTo(9001);
		assertThat(mvc.delete().uri("/api/v1/expenses/{uuid}", expense.getUuid()))
				.bodyJson().extractingPath("$.error.code").isEqualTo(9001);

		assertThat(send(mvc.put().uri("/api/v1/expenses/{uuid}/settled", expense.getUuid()), """
				{"isSettled": true}""")).hasStatus(HttpStatus.NO_CONTENT);
		assertThat(mvc.get().uri("/api/v1/expenses/{uuid}", expense.getUuid())).bodyJson()
				.extractingPath("$.data.isSettled").isEqualTo(true);
	}

	@Test
	void deletingAnOpenEventLeavesItsExpensesLoose() {
		assertThat(mvc.delete().uri("/api/v1/events/{uuid}", eventUuid)).hasStatus(HttpStatus.NO_CONTENT);
		entityManager.flush();
		entityManager.clear();

		assertThat(mvc.get().uri("/api/v1/expenses/{uuid}", ledger.expenses.getFirst().getUuid())).bodyJson()
				.extractingPath("$.data.eventUuid").isNull();
		assertThat(mvc.get().uri("/api/v1/expenses?looseOnly=true")).bodyJson()
				.extractingPath("$.data").asArray().hasSize(2);
	}

}
