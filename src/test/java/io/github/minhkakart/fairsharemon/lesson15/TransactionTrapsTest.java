package io.github.minhkakart.fairsharemon.lesson15;

import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.lesson15.Traps.MemberRenamer;
import io.github.minhkakart.fairsharemon.lesson15.Traps.Outer;
import io.github.minhkakart.fairsharemon.lesson15.Traps.ReceiptImport;
import io.github.minhkakart.fairsharemon.lesson15.Traps.ReceiptUnreadableException;
import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.testsupport.Ledger;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.dao.PermissionDeniedDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.UnexpectedRollbackException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * What @Transactional really does, checked against the database after each call. Not
 * @Transactional itself: every call here must commit or roll back for real.
 */
@IntegrationTest
@Import(Traps.class)
class TransactionTrapsTest {

	@Autowired
	ReceiptImport receiptImport;

	@Autowired
	MemberRenamer renamer;

	@Autowired
	Outer outer;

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

	private Member member;

	private final String expenseName = "Receipt " + System.nanoTime();

	@BeforeEach
	void setUp() {
		ledger = new Ledger(currentUser.id(), members, categories, tags, expenses);
		member = ledger.members.getFirst();
	}

	@AfterEach
	void tearDown() {
		jdbc.update("DELETE FROM expenses WHERE name = ?", expenseName);
		ledger.delete(jdbc);
	}

	private int expensesSaved() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM expenses WHERE name = ?", Integer.class, expenseName);
	}

	private String nameInTheDatabase() {
		return jdbc.queryForObject("SELECT name FROM members WHERE id = ?", String.class, member.getId());
	}

	@Nested
	class CheckedExceptions {

		@Test
		void aRuntimeExceptionRollsBack() {
			assertThatExceptionOfType(IllegalStateException.class).isThrownBy(
					() -> receiptImport.importUnchecked(expenseName, member, ledger.categories.getFirst()));

			assertThat(expensesSaved()).isZero();
		}

		@Test
		void aCheckedExceptionCommitsWhatWasSavedBeforeIt() {
			assertThatExceptionOfType(ReceiptUnreadableException.class).isThrownBy(
					() -> receiptImport.importChecked(expenseName, member, ledger.categories.getFirst()));

			// The caller got an exception, and the half-imported expense is in the database.
			assertThat(expensesSaved()).isEqualTo(1);
		}

		@Test
		void rollbackForMakesItRollBack() {
			assertThatExceptionOfType(ReceiptUnreadableException.class).isThrownBy(
					() -> receiptImport.importCheckedWithRollbackFor(expenseName, member, ledger.categories.getFirst()));

			assertThat(expensesSaved()).isZero();
		}

	}

	@Nested
	class SelfInvocation {

		@Test
		void throughTheProxyThereIsATransaction() {
			assertThat(renamer.renameInTransaction(member.getId(), "Through the proxy")).isTrue();
			assertThat(nameInTheDatabase()).isEqualTo("Through the proxy");
		}

		@Test
		void throughThisThereIsNone() {
			boolean active = renamer.renameThroughThis(member.getId(), "Through this");

			assertThat(active).isFalse();
			// No transaction: findById returned a detached entity, and the rename went nowhere.
			assertThat(nameInTheDatabase()).isEqualTo(member.getName());
		}

	}

	@Nested
	class ReadOnly {

		@Test
		void aChangeIsNotSaved() {
			renamer.renameReadOnly(member.getId(), "Read only");

			assertThat(nameInTheDatabase()).isEqualTo(member.getName());
		}

		@Test
		void notEvenWithAnExplicitFlush() {
			// Spring tells Hibernate the session is read-only: the entities it loads are not
			// dirty-checked at all, so a flush finds nothing to send.
			renamer.renameReadOnlyAndFlush(member.getId(), "Read only, flushed");

			assertThat(nameInTheDatabase()).isEqualTo(member.getName());
		}

		@Test
		void andMariaDbRefusesAPlainSqlWrite() {
			// The connection is read-only too, and MariaDB enforces it.
			assertThatExceptionOfType(PermissionDeniedDataAccessException.class)
					.isThrownBy(() -> renamer.updateWithSqlReadOnly(member.getId(), "Plain SQL"))
					.withMessageContaining("READ ONLY transaction");
			assertThat(nameInTheDatabase()).isEqualTo(member.getName());
		}

	}

	@Nested
	class CatchingTheInnerException {

		@Test
		void theOuterTransactionIsAlreadyMarkedRollbackOnly() {
			// The inner method joined the outer transaction, and its exception marked the whole
			// transaction for rollback before the outer method caught it.
			assertThatExceptionOfType(UnexpectedRollbackException.class)
					.isThrownBy(() -> outer.renameAndSwallow(member.getId(), "Swallowed"))
					.withMessageContaining("rollback-only");
			assertThat(nameInTheDatabase()).isEqualTo(member.getName());
		}

		@Test
		void withRequiresNewOnlyTheInnerTransactionRollsBack() {
			outer.renameAndSwallowRequiresNew(member.getId(), "Kept");

			assertThat(nameInTheDatabase()).isEqualTo("Kept");
		}

	}

}
