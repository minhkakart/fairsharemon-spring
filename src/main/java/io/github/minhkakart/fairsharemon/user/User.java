package io.github.minhkakart.fairsharemon.user;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

/**
 * An account (table {@code users}). Each user owns one ledger. Sign-up and login come in Part 4;
 * until then the only user is the demo user that data.sql inserts.
 */
@Entity
@Table(name = "users")
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	@Column(nullable = false, updatable = false, length = 64)
	private String uuid;

	/** Lowercase login name, unique. */
	@Column(nullable = false, length = 32)
	private String username;

	/** A BCrypt hash from Part 4 on. The demo user has "!", which matches no password. */
	@Column(nullable = false, length = 100)
	private String passwordHash;

	@Column(nullable = false, length = 16)
	private String tier;

	@Column(nullable = false, length = 16)
	private String role;

	@Column(nullable = false, length = 16)
	private String status;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	/** For Hibernate only. */
	protected User() {
	}

	public User(String username, String passwordHash, Instant createdAt) {
		this.username = username;
		this.passwordHash = passwordHash;
		this.tier = "FREE";
		this.role = "USER";
		this.status = "ACTIVE";
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public String getUuid() {
		return uuid;
	}

	public String getUsername() {
		return username;
	}

	public String getTier() {
		return tier;
	}

	public String getRole() {
		return role;
	}

	public String getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
