package io.github.minhkakart.fairsharemon.event;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.UuidGenerator;

/**
 * A group of expenses with dates, such as a trip (table {@code events}). Open while expenses are
 * added; closing it is one-way, and a closed event's expenses and shares can no longer change,
 * except their settled flag.
 */
@Entity
@Table(name = "events")
public class Event {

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
	private Instant startDate;

	@Column(nullable = false)
	private Instant endDate;

	@Column(name = "is_closed", nullable = false)
	private boolean closed;

	private Instant closedAt;

	/** Optimistic lock: Hibernate adds "AND version = ?" to every UPDATE of this row and increments it. */
	@Version
	private long version;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	/** Kept by the database (ON UPDATE CURRENT_TIMESTAMP); read only. */
	@Column(insertable = false, updatable = false)
	private Instant updatedAt;

	protected Event() {
	}

	public Event(long userId, String name, String description, Instant startDate, Instant endDate, Instant createdAt) {
		this.userId = userId;
		change(name, description, startDate, endDate);
		this.createdAt = createdAt;
	}

	public void change(String name, String description, Instant startDate, Instant endDate) {
		this.name = name;
		this.description = description;
		this.startDate = startDate;
		this.endDate = endDate;
	}

	public void close(Instant now) {
		this.closed = true;
		this.closedAt = now;
	}

	/** Both ends inclusive. */
	public boolean covers(Instant time) {
		return !time.isBefore(startDate) && !time.isAfter(endDate);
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

	public Instant getStartDate() {
		return startDate;
	}

	public Instant getEndDate() {
		return endDate;
	}

	public boolean isClosed() {
		return closed;
	}

	public Instant getClosedAt() {
		return closedAt;
	}

	public long getVersion() {
		return version;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
