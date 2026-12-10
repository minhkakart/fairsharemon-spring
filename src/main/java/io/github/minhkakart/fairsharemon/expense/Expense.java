package io.github.minhkakart.fairsharemon.expense;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import io.github.minhkakart.fairsharemon.category.Category;
import io.github.minhkakart.fairsharemon.event.Event;
import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.money.Money;
import io.github.minhkakart.fairsharemon.tag.Tag;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

/**
 * One bill (table {@code expenses}): who paid, what for, and the share each member bears. The
 * expense and its shares are one aggregate: shares are created, changed and removed only through
 * the expense, and saving the expense saves them (cascade + orphanRemoval).
 *
 * <p>Every relation is LAZY. @ManyToOne is EAGER by default in JPA, which would load the payer and
 * the category with every expense whether the caller needs them or not; here the query decides
 * (see ExpenseRepository).
 */
@Entity
@Table(name = "expenses")
public class Expense {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	@Column(nullable = false, updatable = false, length = 64)
	private String uuid;

	@Column(name = "user_id", nullable = false, updatable = false)
	private Long userId;

	@Column(nullable = false, length = 200)
	private String name;

	@Column(length = 1000)
	private String description;

	@Column(nullable = false)
	private Instant expenseTime;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "payer_member_id")
	private Member payer;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "category_id")
	private Category category;

	/** Null for a loose expense. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "event_id")
	private Event event;

	@Column(name = "is_settled", nullable = false)
	private boolean settled;

	private Instant settledAt;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@OneToMany(mappedBy = "expense", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<Share> shares = new ArrayList<>();

	@ManyToMany
	@JoinTable(name = "expense_tags",
			joinColumns = @JoinColumn(name = "expense_id"),
			inverseJoinColumns = @JoinColumn(name = "tag_id"))
	private Set<Tag> tags = new HashSet<>();

	protected Expense() {
	}

	public Expense(long userId, String name, Instant expenseTime, Member payer, Category category, Instant createdAt) {
		this.userId = userId;
		this.name = name;
		this.expenseTime = expenseTime;
		this.payer = payer;
		this.category = category;
		this.createdAt = createdAt;
	}

	public Share addShare(Member member, Money amount, Instant now) {
		return addShare(member, amount, null, now);
	}

	public Share addShare(Member member, Money amount, String note, Instant now) {
		Share share = new Share(this, member, amount, now);
		share.change(member, amount, note);
		shares.add(share);
		return share;
	}

	/** orphanRemoval: a share taken out of the list is deleted at the next flush. */
	void removeShare(Share share) {
		shares.remove(share);
	}

	Optional<Share> findShare(String shareUuid) {
		return shares.stream().filter(s -> s.getUuid().equals(shareUuid)).findFirst();
	}

	boolean hasShareFor(Member member) {
		return shares.stream().anyMatch(s -> s.getMember().getId().equals(member.getId()));
	}

	void assignTo(Event event) {
		this.event = event;
	}

	/** The settled flag is the one thing that can change in a closed event. */
	void markSettled(boolean settled, Instant now) {
		this.settled = settled;
		this.settledAt = settled ? now : null;
	}

	void describe(String description) {
		this.description = description;
	}

	public void addTag(Tag tag) {
		tags.add(tag);
	}

	/** Derived, never stored: the sum of the shares. */
	public Money total() {
		return shares.stream().map(Share::getAmount).reduce(Money.ZERO, Money::plus);
	}

	public Long getId() {
		return id;
	}

	public String getUuid() {
		return uuid;
	}

	public Long getUserId() {
		return userId;
	}

	public String getName() {
		return name;
	}

	public String getDescription() {
		return description;
	}

	public Instant getExpenseTime() {
		return expenseTime;
	}

	public Member getPayer() {
		return payer;
	}

	public Category getCategory() {
		return category;
	}

	public Event getEvent() {
		return event;
	}

	public boolean isSettled() {
		return settled;
	}

	public Instant getSettledAt() {
		return settledAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public List<Share> getShares() {
		return Collections.unmodifiableList(shares);
	}

	public Set<Tag> getTags() {
		return Collections.unmodifiableSet(tags);
	}

}
