package io.github.minhkakart.fairsharemon.lesson17;

import java.nio.charset.StandardCharsets;

import com.jayway.jsonpath.JsonPath;
import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.expense.Expense;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.testsupport.Ledger;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** Members, categories and tags: deleting, and what deleted rows still do. Rolled back after each test. */
@IntegrationTest
@AutoConfigureMockMvc
@Transactional
class SoftDeleteApiTest {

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

	private final String suffix = " " + System.nanoTime() % 100_000;

	private MvcTestResult post(String uri, String json) {
		return mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private MvcTestResult put(String uri, String json, Object... vars) {
		return mvc.put().uri(uri, vars).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private static String uuidOf(MvcTestResult result) throws Exception {
		return JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.uuid");
	}

	@Nested
	class Members {

		@Test
		void aDeletedMemberLeavesTheListButNotTheirExpenses() {
			Ledger ledger = new Ledger(currentUser.id(), members, categories, tags, expenses).withExpenses(1);
			Expense expense = ledger.expenses.getFirst();
			Member payer = expense.getPayer();

			assertThat(mvc.delete().uri("/api/v1/members/{uuid}", payer.getUuid())).hasStatus(HttpStatus.NO_CONTENT);

			assertThat(mvc.get().uri("/api/v1/members")).bodyJson()
					.extractingPath("$.data[*].uuid").asArray().doesNotContain(payer.getUuid());
			assertThat(mvc.get().uri("/api/v1/members?includeDeleted=true")).bodyJson()
					.extractingPath("$.data[*].uuid").asArray().contains(payer.getUuid());
			assertThat(mvc.get().uri("/api/v1/expenses/{uuid}", expense.getUuid())).bodyJson()
					.extractingPath("$.data.payer.isDeleted").isEqualTo(true);
		}

		@Test
		void aDeletedMemberCanNoLongerPayForANewExpense() {
			Member gone = new Ledger(currentUser.id(), members, categories, tags, expenses).members.getFirst();
			mvc.delete().uri("/api/v1/members/{uuid}", gone.getUuid()).exchange();

			assertThat(post("/api/v1/expenses", """
					{"name": "Late", "expenseTime": "2026-12-10T12:00:00Z", "payerMemberUuid": "%s"}"""
					.formatted(gone.getUuid())))
					.bodyJson().extractingPath("$.error.code").isEqualTo(6001);
		}

		@Test
		void theOwnerCannotBeDeleted() {
			Member owner = members.findByUserIdAndOwnerRepresentativeTrue(currentUser.id()).orElseThrow();

			assertThat(mvc.delete().uri("/api/v1/members/{uuid}", owner.getUuid()))
					.hasStatus(HttpStatus.BAD_REQUEST)
					.bodyJson().extractingPath("$.error.code").isEqualTo(3001);
		}

	}

	@Nested
	class Categories {

		@Test
		void createRenameDeleteAndTheNameIsFreeAgain() throws Exception {
			String uuid = uuidOf(post("/api/v1/categories", """
					{"name": "Food%s", "color": "#FF7F27", "icon": "bowl"}""".formatted(suffix)));

			// Names compare without regard to case (utf8mb4_unicode_ci).
			assertThat(post("/api/v1/categories", """
					{"name": "FOOD%s", "color": "#FF7F27"}""".formatted(suffix)))
					.bodyJson().extractingPath("$.error.code").isEqualTo(4001);
			assertThat(put("/api/v1/categories/{uuid}", """
					{"name": "Meals%s", "color": "#00A2E8"}""".formatted(suffix), uuid))
					.hasStatusOk().bodyJson().extractingPath("$.data.color").isEqualTo("#00A2E8");

			assertThat(mvc.delete().uri("/api/v1/categories/{uuid}", uuid)).hasStatus(HttpStatus.NO_CONTENT);
			assertThat(mvc.get().uri("/api/v1/categories/{uuid}", uuid)).hasStatusOk()
					.bodyJson().extractingPath("$.data.isDeleted").isEqualTo(true);
			assertThat(post("/api/v1/categories", """
					{"name": "Meals%s", "color": "#00A2E8"}""".formatted(suffix)))
					.hasStatus(HttpStatus.CREATED);
		}

		@Test
		void theDefaultCannotBeDeleted() {
			String general = categories.findFirstByUserIdAndDefaultCategoryTrueAndDeletedFalse(currentUser.id())
					.orElseThrow().getUuid();

			assertThat(mvc.delete().uri("/api/v1/categories/{uuid}", general))
					.hasStatus(HttpStatus.BAD_REQUEST)
					.bodyJson().extractingPath("$.error.code").isEqualTo(4002);
		}

		@Test
		void aColorMustBeHex() {
			assertThat(post("/api/v1/categories", """
					{"name": "Odd%s", "color": "orange"}""".formatted(suffix)))
					.hasStatus(HttpStatus.BAD_REQUEST)
					.bodyJson().extractingPath("$.error.code").isEqualTo(1001);
		}

	}

	@Nested
	class Tags {

		@Test
		void aDeletedTagCreatedAgainComesBackWithItsUuid() throws Exception {
			String first = uuidOf(post("/api/v1/tags", """
					{"name": "Trip%s"}""".formatted(suffix)));
			mvc.delete().uri("/api/v1/tags/{uuid}", first).exchange();
			assertThat(mvc.get().uri("/api/v1/tags")).bodyJson()
					.extractingPath("$.data[*].uuid").asArray().doesNotContain(first);

			MvcTestResult again = post("/api/v1/tags", """
					{"name": "trip%s"}""".formatted(suffix));

			assertThat(again).hasStatus(HttpStatus.CREATED);
			assertThat(uuidOf(again)).isEqualTo(first);
			assertThat(again).bodyJson().extractingPath("$.data.isDeleted").isEqualTo(false);
			assertThat(again).bodyJson().extractingPath("$.data.name").isEqualTo("trip" + suffix);
		}

		@Test
		void anActiveNameIsTaken() throws Exception {
			uuidOf(post("/api/v1/tags", """
					{"name": "Team%s"}""".formatted(suffix)));
			String other = uuidOf(post("/api/v1/tags", """
					{"name": "Weekend%s"}""".formatted(suffix)));

			assertThat(post("/api/v1/tags", """
					{"name": "Team%s"}""".formatted(suffix)))
					.bodyJson().extractingPath("$.error.code").isEqualTo(5001);
			assertThat(put("/api/v1/tags/{uuid}", """
					{"name": "Team%s"}""".formatted(suffix), other))
					.bodyJson().extractingPath("$.error.code").isEqualTo(5001);
		}

	}

}
