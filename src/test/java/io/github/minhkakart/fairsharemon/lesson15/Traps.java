package io.github.minhkakart.fairsharemon.lesson15;

import java.time.Instant;

import io.github.minhkakart.fairsharemon.category.Category;
import io.github.minhkakart.fairsharemon.expense.Expense;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.money.Money;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Small beans that each walk into one @Transactional trap. They are beans, created by Spring, so
 * that calls from the tests go through the transaction proxy, as calls between real services do.
 */
@TestConfiguration(proxyBeanMethods = false)
class Traps {

	@Bean
	ReceiptImport receiptImport(ExpenseRepository expenses) {
		return new ReceiptImport(expenses);
	}

	@Bean
	MemberRenamer memberRenamer(MemberRepository members, JdbcTemplate jdbc) {
		return new MemberRenamer(members, jdbc);
	}

	@Bean
	Strict strict() {
		return new Strict();
	}

	@Bean
	Outer outer(MemberRepository members, Strict strict) {
		return new Outer(members, strict);
	}

	/** A checked exception: the compiler makes every caller deal with it. */
	static class ReceiptUnreadableException extends Exception {

		ReceiptUnreadableException() {
			super("receipt.jpg: unreadable");
		}

	}

	/**
	 * Saves the expense, then reads the receipt's lines to make the shares, and the receipt turns
	 * out to be unreadable. Three versions that differ only in what they throw and declare.
	 */
	static class ReceiptImport {

		private final ExpenseRepository expenses;

		ReceiptImport(ExpenseRepository expenses) {
			this.expenses = expenses;
		}

		private void saveTheExpense(String name, Member payer, Category category) {
			Expense expense = new Expense(payer.getUserId(), name, Instant.now(), payer, category, Instant.now());
			expense.addShare(payer, Money.ZERO, Instant.now());
			expenses.save(expense);
		}

		@Transactional
		public void importChecked(String name, Member payer, Category category) throws ReceiptUnreadableException {
			saveTheExpense(name, payer, category);
			throw new ReceiptUnreadableException();
		}

		@Transactional
		public void importUnchecked(String name, Member payer, Category category) {
			saveTheExpense(name, payer, category);
			throw new IllegalStateException("receipt.jpg: unreadable");
		}

		@Transactional(rollbackFor = Exception.class)
		public void importCheckedWithRollbackFor(String name, Member payer, Category category)
				throws ReceiptUnreadableException {
			saveTheExpense(name, payer, category);
			throw new ReceiptUnreadableException();
		}

	}

	static class MemberRenamer {

		private final MemberRepository members;

		private final JdbcTemplate jdbc;

		MemberRenamer(MemberRepository members, JdbcTemplate jdbc) {
			this.members = members;
			this.jdbc = jdbc;
		}

		/** Self-invocation: "this.renameInTransaction" is a plain Java call, not a call to the proxy. */
		public boolean renameThroughThis(long memberId, String name) {
			return renameInTransaction(memberId, name);
		}

		/** Returns whether a transaction was active while it ran. */
		@Transactional
		public boolean renameInTransaction(long memberId, String name) {
			members.findById(memberId).orElseThrow().rename(name);
			return TransactionSynchronizationManager.isActualTransactionActive();
		}

		@Transactional(readOnly = true)
		public void renameReadOnly(long memberId, String name) {
			members.findById(memberId).orElseThrow().rename(name);
		}

		@Transactional(readOnly = true)
		public void renameReadOnlyAndFlush(long memberId, String name) {
			members.findById(memberId).orElseThrow().rename(name);
			members.flush();
		}

		@Transactional(readOnly = true)
		public int updateWithSqlReadOnly(long memberId, String name) {
			return jdbc.update("UPDATE members SET name = ? WHERE id = ?", name, memberId);
		}

	}

	static class Strict {

		@Transactional
		public void refuse() {
			throw new IllegalStateException("no");
		}

		@Transactional(propagation = Propagation.REQUIRES_NEW)
		public void refuseInItsOwnTransaction() {
			throw new IllegalStateException("no");
		}

	}

	/** Catches the inner bean's exception and carries on, as if nothing happened. */
	static class Outer {

		private final MemberRepository members;

		private final Strict strict;

		Outer(MemberRepository members, Strict strict) {
			this.members = members;
			this.strict = strict;
		}

		@Transactional
		public void renameAndSwallow(long memberId, String name) {
			members.findById(memberId).orElseThrow().rename(name);
			try {
				strict.refuse();
			}
			catch (IllegalStateException ignored) {
				// "It failed, but that part was optional."
			}
		}

		@Transactional
		public void renameAndSwallowRequiresNew(long memberId, String name) {
			members.findById(memberId).orElseThrow().rename(name);
			try {
				strict.refuseInItsOwnTransaction();
			}
			catch (IllegalStateException ignored) {
			}
		}

	}

}
