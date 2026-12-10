package io.github.minhkakart.fairsharemon.expense;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import io.github.minhkakart.fairsharemon.category.Category;
import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.event.Event;
import io.github.minhkakart.fairsharemon.event.EventLocks;
import io.github.minhkakart.fairsharemon.event.EventRepository;
import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.money.Money;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Every change to an expense or its shares. The class-level @Transactional puts each public
 * method in one transaction: the expense, its shares and its tags are written together or not at
 * all. Each failure below is an AppException, a RuntimeException, which is what Spring rolls back
 * on by default. A checked exception would commit whatever was written before it (lesson 15).
 */
@Service
@Transactional
public class ExpenseService {

	private final ExpenseRepository expenses;

	private final MemberRepository members;

	private final CategoryRepository categories;

	private final TagRepository tags;

	private final CurrentUser currentUser;

	private final Clock clock;

	private final EventRepository events;

	private final EventLocks locks;

	public ExpenseService(ExpenseRepository expenses, MemberRepository members, CategoryRepository categories,
			TagRepository tags, CurrentUser currentUser, Clock clock, EventRepository events, EventLocks locks) {
		this.events = events;
		this.locks = locks;
		this.expenses = expenses;
		this.members = members;
		this.categories = categories;
		this.tags = tags;
		this.currentUser = currentUser;
		this.clock = clock;
	}

	/**
	 * No payer: the ledger owner pays. No category: the default one. The owner always has a share,
	 * added at 0 when the request doesn't name them, so "what does the owner owe" has a row to
	 * point at in every expense.
	 */
	public ExpenseResponse create(CreateExpenseRequest request) {
		long userId = currentUser.id();
		Instant now = clock.instant();

		Member owner = members.findByUserIdAndOwnerRepresentativeTrue(userId)
				.orElseThrow(() -> new AppException(ErrorCode.EXPENSE_PAYER_INVALID));
		Member payer = isBlank(request.payerMemberUuid()) ? owner
				: members.findByUuidAndUserIdAndDeletedFalse(request.payerMemberUuid(), userId)
						.orElseThrow(() -> new AppException(ErrorCode.EXPENSE_PAYER_INVALID));
		Category category = (isBlank(request.categoryUuid())
				? categories.findFirstByUserIdAndDefaultCategoryTrueAndDeletedFalse(userId)
				: categories.findByUuidAndUserIdAndDeletedFalse(request.categoryUuid(), userId))
				.orElseThrow(() -> new AppException(ErrorCode.EXPENSE_CATEGORY_INVALID));

		Expense expense = new Expense(userId, request.name().strip(), request.expenseTime().toInstant(), payer, category,
				now);
		expense.describe(clean(request.description()));

		for (String tagUuid : new LinkedHashSet<>(orEmpty(request.tagUuids()))) {
			expense.addTag(tags.findByUuidAndUserIdAndDeletedFalse(tagUuid, userId)
					.orElseThrow(() -> new AppException(ErrorCode.EXPENSE_TAG_INVALID)));
		}
		for (CreateShareInput input : orEmpty(request.shares())) {
			Member member = activeMember(input.memberUuid(), userId);
			if (expense.hasShareFor(member)) {
				throw new AppException(ErrorCode.DUPLICATE_SHARE_MEMBER);
			}
			expense.addShare(member, new Money(input.amount()), clean(input.note()), now);
		}
		if (!expense.hasShareFor(owner)) {
			expense.addShare(owner, Money.ZERO, now);
		}
		if (!isBlank(request.eventUuid())) {
			Event event = events.findByUuidAndUserId(request.eventUuid(), userId)
					.orElseThrow(() -> new AppException(ErrorCode.EVENT_NOT_FOUND));
			locks.requireOpen(event);
			if (!event.covers(expense.getExpenseTime())) {
				throw new AppException(ErrorCode.EXPENSE_TIME_OUT_OF_EVENT_RANGE);
			}
			expense.assignTo(event);
		}

		return ExpenseResponse.from(expenses.save(expense));
	}

	public void delete(String expenseUuid) {
		expenses.delete(writable(expenseUuid));
	}

	/** Put the expense in an event, or move it to another one. Both must be open. */
	public ExpenseResponse assignEvent(String expenseUuid, String eventUuid) {
		Expense expense = writable(expenseUuid);
		Event target = events.findByUuidAndUserId(eventUuid, expense.getUserId())
				.orElseThrow(() -> new AppException(ErrorCode.EVENT_NOT_FOUND));
		locks.requireOpen(target);
		if (!target.covers(expense.getExpenseTime())) {
			throw new AppException(ErrorCode.EXPENSE_TIME_OUT_OF_EVENT_RANGE);
		}
		expense.assignTo(target);
		return ExpenseResponse.from(expense);
	}

	public void removeEvent(String expenseUuid) {
		writable(expenseUuid).assignTo(null);
	}

	/** The one write a closed event allows: no lock, no check. */
	public void setSettled(String expenseUuid, boolean settled) {
		find(expenseUuid).markSettled(settled, clock.instant());
	}

	public ShareResponse addShare(String expenseUuid, CreateShareInput input) {
		Expense expense = writable(expenseUuid);
		Member member = activeMember(input.memberUuid(), expense.getUserId());
		if (expense.hasShareFor(member)) {
			throw new AppException(ErrorCode.DUPLICATE_SHARE_MEMBER);
		}
		Share share = expense.addShare(member, new Money(input.amount()), clean(input.note()), clock.instant());
		// The share is saved by cascade at the next flush; its uuid is generated then. Flush now,
		// so the response has it.
		expenses.flush();
		return ShareResponse.from(share);
	}

	public ShareResponse updateShare(String expenseUuid, String shareUuid, CreateShareInput input) {
		Expense expense = writable(expenseUuid);
		Share share = findShare(expense, shareUuid);
		Member member = activeMember(input.memberUuid(), expense.getUserId());
		boolean memberChanges = !member.getId().equals(share.getMember().getId());
		if (memberChanges && share.getMember().isOwnerRepresentative()) {
			throw new AppException(ErrorCode.OWNER_REPRESENTATIVE_SHARE_NOT_DELETABLE);
		}
		if (memberChanges && expense.hasShareFor(member)) {
			throw new AppException(ErrorCode.DUPLICATE_SHARE_MEMBER);
		}
		share.change(member, new Money(input.amount()), clean(input.note()));
		return ShareResponse.from(share);
	}

	public void deleteShare(String expenseUuid, String shareUuid) {
		Expense expense = writable(expenseUuid);
		Share share = findShare(expense, shareUuid);
		if (share.getMember().isOwnerRepresentative()) {
			throw new AppException(ErrorCode.OWNER_REPRESENTATIVE_SHARE_NOT_DELETABLE);
		}
		expense.removeShare(share);
	}

	/** The expense, after its event (if any) is locked and found open. */
	private Expense writable(String expenseUuid) {
		Expense expense = find(expenseUuid);
		locks.requireOpen(expense.getEvent());
		return expense;
	}

	private Expense find(String expenseUuid) {
		return expenses.findByUuidAndUserId(expenseUuid, currentUser.id())
				.orElseThrow(() -> new AppException(ErrorCode.EXPENSE_NOT_FOUND));
	}

	private static Share findShare(Expense expense, String shareUuid) {
		return expense.findShare(shareUuid).orElseThrow(() -> new AppException(ErrorCode.SHARE_NOT_FOUND));
	}

	private Member activeMember(String memberUuid, long userId) {
		return members.findByUuidAndUserIdAndDeletedFalse(memberUuid, userId)
				.orElseThrow(() -> new AppException(ErrorCode.SHARE_MEMBER_INVALID));
	}

	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}

	private static String clean(String value) {
		return isBlank(value) ? null : value.strip();
	}

	private static <T> List<T> orEmpty(List<T> list) {
		return list == null ? List.of() : list;
	}

}
