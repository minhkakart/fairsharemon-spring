package io.github.minhkakart.fairsharemon.testsupport;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import io.github.minhkakart.fairsharemon.category.Category;
import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.expense.Expense;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.money.Money;
import io.github.minhkakart.fairsharemon.tag.Tag;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Test data for one ledger: four members, two categories, three tags, and any number of expenses
 * with three shares and two tags each. Payers and categories repeat, as in a real ledger.
 */
public final class Ledger {

	public static final Instant T0 = Instant.parse("2026-12-01T05:00:00Z");

	public final long userId;

	public final List<Member> members = new ArrayList<>();

	public final List<Category> categories = new ArrayList<>();

	public final List<Tag> tags = new ArrayList<>();

	public final List<Expense> expenses = new ArrayList<>();

	private final MemberRepository memberRepository;

	private final ExpenseRepository expenseRepository;

	public Ledger(long userId, MemberRepository members, CategoryRepository categories, TagRepository tags,
			ExpenseRepository expenses) {
		this.userId = userId;
		this.memberRepository = members;
		this.expenseRepository = expenses;
		String suffix = " " + System.nanoTime() % 100_000;
		for (String name : List.of("Lan", "Huy", "Anh", "Binh")) {
			this.members.add(members.save(new Member(userId, name + suffix, false, T0)));
		}
		this.categories.add(categories.save(new Category(userId, "Food" + suffix, "#FF7F27", false, T0)));
		this.categories.add(categories.save(new Category(userId, "Travel" + suffix, "#ED1C24", false, T0)));
		for (String name : List.of("Trip", "Team", "Weekend")) {
			this.tags.add(tags.save(new Tag(userId, name + suffix, T0)));
		}
	}

	/** Adds n expenses, one hour apart, the newest last. */
	public Ledger withExpenses(int n) {
		for (int i = 0; i < n; i++) {
			Member payer = members.get(i % members.size());
			Expense expense = new Expense(userId, "Expense " + i, T0.plusSeconds(3600L * i), payer,
					categories.get(i % categories.size()), T0);
			for (int s = 0; s < 3; s++) {
				expense.addShare(members.get((i + s) % members.size()), Money.of(10_000L * (s + 1)), T0);
			}
			expense.addTag(tags.get(i % tags.size()));
			expense.addTag(tags.get((i + 1) % tags.size()));
			expenses.add(expenseRepository.save(expense));
		}
		return this;
	}

	/** For tests that commit: removes everything this ledger created. */
	public void delete(JdbcTemplate jdbc) {
		expenses.forEach(e -> jdbc.update("DELETE FROM expenses WHERE id = ?", e.getId())); // shares, expense_tags cascade
		tags.forEach(t -> jdbc.update("DELETE FROM tags WHERE id = ?", t.getId()));
		categories.forEach(c -> jdbc.update("DELETE FROM categories WHERE id = ?", c.getId()));
		members.forEach(m -> jdbc.update("DELETE FROM members WHERE id = ?", m.getId()));
	}

	public MemberRepository memberRepository() {
		return memberRepository;
	}

}
