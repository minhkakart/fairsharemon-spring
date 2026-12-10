package io.github.minhkakart.fairsharemon.tag;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

/** A free label on expenses (table {@code tags}), such as "Trip" or "Team lunch". Soft-deleted. */
@Entity
@Table(name = "tags")
public class Tag {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	@Column(nullable = false, updatable = false, length = 64)
	private String uuid;

	@Column(name = "user_id", nullable = false, updatable = false)
	private Long userId;

	@Column(nullable = false, length = 100)
	private String name;

	@Column(name = "is_deleted", nullable = false)
	private boolean deleted;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected Tag() {
	}

	public Tag(long userId, String name, Instant createdAt) {
		this.userId = userId;
		this.name = name;
		this.createdAt = createdAt;
	}

	public void rename(String name) {
		this.name = name;
	}

	public void markDeleted() {
		this.deleted = true;
	}

	/** A deleted tag created again by name comes back, with its uuid and its old expenses. */
	public void reactivate(String name) {
		this.name = name;
		this.deleted = false;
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

	public boolean isDeleted() {
		return deleted;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
