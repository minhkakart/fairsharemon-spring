package io.github.minhkakart.elsewhere.lesson17;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;

/**
 * Lesson 17: the members and expenses tables mapped the other way, with soft delete as a global
 * filter. Outside the application's package on purpose, so the application never scans them;
 * the test builds its own EntityManagerFactory with only these classes.
 */
public final class Filtered {

	private Filtered() {
	}

	/** Every query on members gets "AND is_deleted = 0", written by Hibernate. */
	@Entity(name = "RestrictedMember")
	@Table(name = "members")
	@SQLRestriction("is_deleted = 0")
	public static class RestrictedMember {

		@Id
		Long id;

		String name;

		public String getName() {
			return name;
		}

	}

	@Entity(name = "ExpenseWithRestrictedPayer")
	@Table(name = "expenses")
	public static class ExpenseWithRestrictedPayer {

		@Id
		Long id;

		String name;

		@ManyToOne(fetch = FetchType.LAZY)
		@JoinColumn(name = "payer_member_id")
		RestrictedMember payer;

		public RestrictedMember getPayer() {
			return payer;
		}

	}

	/** Hibernate's own soft delete: remove() becomes an UPDATE, and every read skips the row. */
	@Entity(name = "SoftMember")
	@Table(name = "members")
	@SoftDelete(columnName = "is_deleted", strategy = SoftDeleteType.DELETED)
	public static class SoftMember {

		@Id
		Long id;

		String name;

		public String getName() {
			return name;
		}

	}

	@Entity(name = "ExpenseWithSoftPayer")
	@Table(name = "expenses")
	public static class ExpenseWithSoftPayer {

		@Id
		Long id;

		String name;

		@ManyToOne(fetch = FetchType.LAZY)
		@JoinColumn(name = "payer_member_id")
		SoftMember payer;

		public SoftMember getPayer() {
			return payer;
		}

	}

}
