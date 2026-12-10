package io.github.minhkakart.fairsharemon.lesson16;

import java.util.Map;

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
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The first version of the paged list: Spring Data's Pageable taken straight from the query
 * string. It works, and it hands the client more than intended. Test-only; the app uses
 * PageQuery instead.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import(RawPageableTest.RawPageableController.class)
@Transactional
class RawPageableTest {

	@RestController
	static class RawPageableController {

		private final ExpenseRepository expenses;

		private final CurrentUser currentUser;

		RawPageableController(ExpenseRepository expenses, CurrentUser currentUser) {
			this.expenses = expenses;
			this.currentUser = currentUser;
		}

		@GetMapping("/lesson16/raw-expenses")
		Map<String, Object> list(Pageable pageable) {
			Page<Expense> page = expenses.findAll((root, query, cb) -> cb.equal(root.get("userId"), currentUser.id()),
					pageable);
			return Map.of("number", page.getNumber(), "size", page.getSize(),
					"names", page.getContent().stream().map(Expense::getName).toList());
		}

	}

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

	@BeforeEach
	void seed() {
		new Ledger(currentUser.id(), members, categories, tags, expenses).withExpenses(6);
		entityManager.flush();
		entityManager.clear();
	}

	@Test
	void pageOneIsTheSecondPage() {
		var json = assertThat(mvc.get().uri("/lesson16/raw-expenses?page=1&size=4&sort=name")).hasStatusOk().bodyJson();
		json.extractingPath("$.data.number").isEqualTo(1);
		json.extractingPath("$.data.names").asArray().containsExactly("Expense 4", "Expense 5");
	}

	@Test
	void aMillionRowsIsQuietlyCutTo2000() {
		assertThat(mvc.get().uri("/lesson16/raw-expenses?size=1000000")).hasStatusOk()
				.bodyJson().extractingPath("$.data.size").isEqualTo(2000);
	}

	@Test
	void anyPathTheEntityReachesIsSortable() {
		// Sorting by the payer's name joins the members table: a sort nobody planned an index for.
		assertThat(mvc.get().uri("/lesson16/raw-expenses?sort=payer.name")).hasStatusOk();
	}

	@Test
	void aSortByAFieldThatDoesNotExistIsA500() {
		assertThat(mvc.get().uri("/lesson16/raw-expenses?sort=nope"))
				.hasStatus(HttpStatus.INTERNAL_SERVER_ERROR)
				.bodyJson().extractingPath("$.error.code").isEqualTo(1000);
	}

}
