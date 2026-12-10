package io.github.minhkakart.fairsharemon.category;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

/**
 * What an expense was for (table {@code categories}). Each ledger has exactly one default
 * category. Soft-deleted; the name is unique among the active ones (V2's active_name column,
 * which this entity doesn't map).
 */
@Entity
@Table(name = "categories")
public class Category {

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

	/** #RRGGBB, checked by the database. */
	@Column(nullable = false, length = 7)
	private String color;

	@Column(length = 50)
	private String icon;

	@Column(name = "is_default", nullable = false)
	private boolean defaultCategory;

	@Column(name = "is_deleted", nullable = false)
	private boolean deleted;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected Category() {
	}

	public Category(long userId, String name, String color, boolean defaultCategory, Instant createdAt) {
		this.userId = userId;
		this.name = name;
		this.color = color;
		this.defaultCategory = defaultCategory;
		this.createdAt = createdAt;
	}

	public void change(String name, String color, String icon) {
		this.name = name;
		this.color = color;
		this.icon = icon;
	}

	public void makeDefault() {
		this.defaultCategory = true;
	}

	public void unsetDefault() {
		this.defaultCategory = false;
	}

	public void markDeleted() {
		this.deleted = true;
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

	public String getColor() {
		return color;
	}

	public String getIcon() {
		return icon;
	}

	public boolean isDefaultCategory() {
		return defaultCategory;
	}

	public boolean isDeleted() {
		return deleted;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
