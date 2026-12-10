package io.github.minhkakart.fairsharemon.lesson12;

import io.github.minhkakart.fairsharemon.user.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * The rules the migrations put in the database itself, tested with plain SQL so that no Java code
 * can help. Each test runs in a transaction that is rolled back.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SchemaRulesTest {

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	CurrentUser currentUser;

	private long userId;

	private long ownerMemberId;

	private int counter;

	@BeforeEach
	void setUp() {
		userId = currentUser.id();
		ownerMemberId = jdbc.queryForObject(
				"SELECT id FROM members WHERE user_id = ? AND is_owner_representative = 1", Long.class, userId);
	}

	private String uuid() {
		return "lesson12-" + System.nanoTime() + "-" + counter++;
	}

	private long insertTag(long ownerId, String name) {
		jdbc.update("INSERT INTO tags (uuid, user_id, name, created_at) VALUES (?, ?, ?, UTC_TIMESTAMP(6))",
				uuid(), ownerId, name);
		return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
	}

	private void deleteTag(long id) {
		jdbc.update("UPDATE tags SET is_deleted = 1 WHERE id = ?", id);
	}

	private long insertExpense() {
		jdbc.update("""
				INSERT INTO categories (uuid, user_id, name, color, created_at)
				VALUES (?, ?, ?, '#FF7F27', UTC_TIMESTAMP(6))""", uuid(), userId, "Category " + uuid());
		long categoryId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
		jdbc.update("""
				INSERT INTO expenses (uuid, user_id, name, expense_time, payer_member_id, category_id, created_at)
				VALUES (?, ?, 'Dinner', UTC_TIMESTAMP(6), ?, ?, UTC_TIMESTAMP(6))""",
				uuid(), userId, ownerMemberId, categoryId);
		return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
	}

	private void insertShare(long expenseId, String amount) {
		jdbc.update("""
				INSERT INTO shares (uuid, expense_id, member_id, amount, created_at)
				VALUES (?, ?, ?, ?, UTC_TIMESTAMP(6))""", uuid(), expenseId, ownerMemberId, amount);
	}

	@Test
	void aNegativeShareIsRejectedByTheDatabase() {
		long expenseId = insertExpense();

		assertThatExceptionOfType(DataIntegrityViolationException.class)
				.isThrownBy(() -> insertShare(expenseId, "-1"))
				.withMessageContaining("ck_shares_amount_non_negative");
	}

	@Test
	void aShareOfZeroIsFine() {
		long expenseId = insertExpense();

		assertThatCode(() -> insertShare(expenseId, "0")).doesNotThrowAnyException();
	}

	@Test
	void aMemberHasAtMostOneSharePerExpense() {
		long expenseId = insertExpense();
		insertShare(expenseId, "50000");

		assertThatExceptionOfType(DuplicateKeyException.class)
				.isThrownBy(() -> insertShare(expenseId, "20000"))
				.withMessageContaining("ux_shares_expense_member");
	}

	@Test
	void anEventCannotEndBeforeItStarts() {
		assertThatExceptionOfType(DataIntegrityViolationException.class)
				.isThrownBy(() -> jdbc.update("""
						INSERT INTO events (uuid, user_id, name, start_date, end_date, created_at)
						VALUES (?, ?, 'Trip', '2026-12-20', '2026-12-19', UTC_TIMESTAMP(6))""", uuid(), userId))
				.withMessageContaining("ck_events_date_range");
	}

	@Test
	void aCategoryColourMustBeAHexColour() {
		assertThatExceptionOfType(DataIntegrityViolationException.class)
				.isThrownBy(() -> jdbc.update("""
						INSERT INTO categories (uuid, user_id, name, color, created_at)
						VALUES (?, ?, 'Food', 'orange', UTC_TIMESTAMP(6))""", uuid(), userId))
				.withMessageContaining("ck_categories_color");
	}

	@Test
	void twoActiveTagsCannotShareAName() {
		insertTag(userId, "Trip");

		assertThatExceptionOfType(DuplicateKeyException.class)
				.isThrownBy(() -> insertTag(userId, "Trip"))
				.withMessageContaining("ux_tags_user_active_name");
	}

	@Test
	void theComparisonIgnoresCase() {
		insertTag(userId, "Trip");

		assertThatExceptionOfType(DuplicateKeyException.class).isThrownBy(() -> insertTag(userId, "TRIP"));
	}

	@Test
	void aDeletedTagFreesItsName() {
		deleteTag(insertTag(userId, "Trip"));

		assertThatCode(() -> insertTag(userId, "Trip")).doesNotThrowAnyException();
	}

	@Test
	void anyNumberOfDeletedTagsCanShareAName() {
		deleteTag(insertTag(userId, "Trip"));
		deleteTag(insertTag(userId, "Trip"));

		assertThatCode(() -> insertTag(userId, "Trip")).doesNotThrowAnyException();
	}

	@Test
	void restoringADeletedTagFailsIfTheNameIsTakenAgain() {
		long old = insertTag(userId, "Trip");
		deleteTag(old);
		insertTag(userId, "Trip");

		assertThatExceptionOfType(DuplicateKeyException.class)
				.isThrownBy(() -> jdbc.update("UPDATE tags SET is_deleted = 0 WHERE id = ?", old));
	}

	@Test
	void anotherLedgerCanUseTheSameName() {
		jdbc.update("INSERT INTO users (uuid, username, password_hash, created_at) VALUES (?, ?, '!', UTC_TIMESTAMP(6))",
				uuid(), "l12-" + (System.nanoTime() % 1_000_000_000));
		long otherUser = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
		insertTag(userId, "Trip");

		assertThatCode(() -> insertTag(otherUser, "Trip")).doesNotThrowAnyException();
	}

}
