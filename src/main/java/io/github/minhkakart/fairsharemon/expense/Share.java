package io.github.minhkakart.fairsharemon.expense;

import java.time.Instant;

import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.money.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

/** How much one member bears of one expense (table {@code shares}). Created only by {@link Expense#addShare}. */
@Entity
@Table(name = "shares")
public class Share {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	@Column(nullable = false, updatable = false, length = 64)
	private String uuid;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "expense_id", updatable = false)
	private Expense expense;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "member_id")
	private Member member;

	/** DECIMAL(18,2), stored through MoneyConverter. */
	@Column(nullable = false, precision = 18, scale = 2)
	private Money amount;

	@Column(length = 500)
	private String note;

	@Column(name = "is_settled", nullable = false)
	private boolean settled;

	private Instant settledAt;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected Share() {
	}

	Share(Expense expense, Member member, Money amount, Instant createdAt) {
		this.expense = expense;
		this.member = member;
		this.amount = amount;
		this.createdAt = createdAt;
	}

	void change(Member member, Money amount, String note) {
		this.member = member;
		this.amount = amount;
		this.note = note;
	}

	public Long getId() {
		return id;
	}

	public String getUuid() {
		return uuid;
	}

	public Expense getExpense() {
		return expense;
	}

	public Member getMember() {
		return member;
	}

	public Money getAmount() {
		return amount;
	}

	public String getNote() {
		return note;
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

}
