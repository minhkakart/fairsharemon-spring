package io.github.minhkakart.fairsharemon.lesson16;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.jayway.jsonpath.JsonPath;

import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.testsupport.Ledger;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Six expenses, one hour apart from T0 (01/12 12:00 in Hanoi): "Expense 0" to "Expense 5".
 * Expense i has category i % 2, tags i % 3 and (i + 1) % 3. Expenses 0 and 3 are settled.
 * Rolled back after each test.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Transactional
class ExpenseFilterAndPageTest {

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

	@BeforeEach
	void seed() {
		ledger = new Ledger(currentUser.id(), members, categories, tags, expenses).withExpenses(6);
		entityManager.flush();
		for (int i : new int[] { 0, 3 }) {
			jdbc.update("UPDATE expenses SET is_settled = 1 WHERE id = ?", ledger.expenses.get(i).getId());
		}
		entityManager.clear();
	}

	private List<String> names(String query, Object... vars) throws Exception {
		MvcTestResult result = mvc.get().uri("/api/v1/expenses" + query, vars).exchange();
		assertThat(result).hasStatusOk();
		return JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data[*].name");
	}

	@Nested
	class Filters {

		@Test
		void noFilterIsEveryExpenseNewestFirst() throws Exception {
			assertThat(names("")).containsExactly("Expense 5", "Expense 4", "Expense 3", "Expense 2", "Expense 1",
					"Expense 0");
		}

		@Test
		void byCategory() throws Exception {
			assertThat(names("?categoryUuid={c}", ledger.categories.get(0).getUuid()))
					.containsExactly("Expense 4", "Expense 2", "Expense 0");
		}

		@Test
		void byTagEachExpenseOnce() throws Exception {
			assertThat(names("?tagUuid={t}", ledger.tags.get(0).getUuid()))
					.containsExactly("Expense 5", "Expense 3", "Expense 2", "Expense 0");
		}

		@Test
		void bySettled() throws Exception {
			assertThat(names("?settled=true")).containsExactly("Expense 3", "Expense 0");
			assertThat(names("?settled=false")).hasSize(4);
		}

		@Test
		void fromAndToAreInclusiveAndTakeAnOffset() throws Exception {
			// T0 + 1 h to T0 + 3 h, written in Hanoi time.
			MvcTestResult result = mvc.get().uri("/api/v1/expenses")
					.param("from", "2026-12-01T13:00:00+07:00")
					.param("to", "2026-12-01T15:00:00+07:00")
					.exchange();
			assertThat(result).hasStatusOk().bodyJson().extractingPath("$.data[*].name").asArray()
					.containsExactly("Expense 3", "Expense 2", "Expense 1");
		}

		@Test
		void filtersCombineWithAnd() throws Exception {
			assertThat(names("?categoryUuid={c}&tagUuid={t}", ledger.categories.get(0).getUuid(),
					ledger.tags.get(0).getUuid())).containsExactly("Expense 2", "Expense 0");
			assertThat(names("?categoryUuid={c}&tagUuid={t}&settled=true", ledger.categories.get(0).getUuid(),
					ledger.tags.get(0).getUuid())).containsExactly("Expense 0");
		}

		@Test
		void anUnknownCategoryIsAnEmptyList() throws Exception {
			assertThat(names("?categoryUuid=no-such-category")).isEmpty();
		}

	}

	@Nested
	class Pages {

		@Test
		void twoPagesOfFour() throws Exception {
			var first = assertThat(mvc.get().uri("/api/v1/expenses/paged?pageSize=4")).hasStatusOk().bodyJson();
			first.extractingPath("$.data.items[*].name").asArray()
					.containsExactly("Expense 5", "Expense 4", "Expense 3", "Expense 2");
			first.extractingPath("$.data.page").isEqualTo(1);
			first.extractingPath("$.data.pageSize").isEqualTo(4);
			first.extractingPath("$.data.totalCount").isEqualTo(6);
			first.extractingPath("$.data.totalPages").isEqualTo(2);

			assertThat(mvc.get().uri("/api/v1/expenses/paged?pageSize=4&page=2")).hasStatusOk()
					.bodyJson().extractingPath("$.data.items[*].name").asArray()
					.containsExactly("Expense 1", "Expense 0");
		}

		@Test
		void sortByAWhitelistedField() throws Exception {
			assertThat(mvc.get().uri("/api/v1/expenses/paged?pageSize=3&sort=name,asc")).hasStatusOk()
					.bodyJson().extractingPath("$.data.items[*].name").asArray()
					.containsExactly("Expense 0", "Expense 1", "Expense 2");
		}

		@Test
		void theFiltersApplyToTheCountToo() throws Exception {
			var json = assertThat(mvc.get().uri("/api/v1/expenses/paged?pageSize=2&tagUuid={t}",
					ledger.tags.get(0).getUuid())).hasStatusOk().bodyJson();
			json.extractingPath("$.data.totalCount").isEqualTo(4);
			json.extractingPath("$.data.totalPages").isEqualTo(2);
		}

		@Test
		void anythingOutsideTheWhitelistIs400BeforeAnyQuery() {
			for (String query : List.of("sort=nope", "sort=payer.name", "sort=name,sideways", "sort=name;drop",
					"pageSize=51", "pageSize=0", "page=0")) {
				assertThat(mvc.get().uri("/api/v1/expenses/paged?" + query))
						.as(query)
						.hasStatus(HttpStatus.BAD_REQUEST)
						.bodyJson().extractingPath("$.error.code").isEqualTo(1001);
			}
		}

	}

}
