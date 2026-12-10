package io.github.minhkakart.fairsharemon.lesson18;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import io.github.minhkakart.fairsharemon.category.CategoryRepository;
import io.github.minhkakart.fairsharemon.event.Event;
import io.github.minhkakart.fairsharemon.event.EventLocks;
import io.github.minhkakart.fairsharemon.event.EventRepository;
import io.github.minhkakart.fairsharemon.event.EventService;
import io.github.minhkakart.fairsharemon.expense.CreateShareInput;
import io.github.minhkakart.fairsharemon.expense.Expense;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.expense.ExpenseService;
import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.money.Money;
import io.github.minhkakart.fairsharemon.tag.TagRepository;
import io.github.minhkakart.fairsharemon.testsupport.IntegrationTest;
import io.github.minhkakart.fairsharemon.testsupport.Ledger;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Two transactions on the same event at the same moment: one writes a share to an expense of
 * the event, the other closes the event. The write runs on a second thread, and latches decide
 * the interleaving, so each test always produces the same order. Committed data, deleted after.
 */
@IntegrationTest
@AutoConfigureMockMvc
class EventRaceTest {

	@Autowired
	MemberRepository members;

	@Autowired
	CategoryRepository categories;

	@Autowired
	TagRepository tags;

	@Autowired
	ExpenseRepository expenses;

	@Autowired
	EventRepository events;

	@Autowired
	EventService eventService;

	@Autowired
	ExpenseService expenseService;

	@Autowired
	EventLocks locks;

	@Autowired
	CurrentUser currentUser;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Autowired
	MockMvcTester mvc;

	private final ExecutorService otherThread = Executors.newSingleThreadExecutor();

	private TransactionTemplate tx;

	private Ledger ledger;

	private Expense expense;

	private Event event;

	private Member newcomer;

	@BeforeEach
	void anExpenseInAnOpenEvent() {
		tx = new TransactionTemplate(transactionManager);
		ledger = new Ledger(currentUser.id(), members, categories, tags, expenses).withExpenses(1);
		expense = ledger.expenses.getFirst();
		newcomer = ledger.members.get(3); // expense 0 has shares for members 0, 1 and 2
		event = events.save(new Event(currentUser.id(), "Trip " + System.nanoTime() % 100_000, null,
				Ledger.T0.minus(Duration.ofDays(1)), Ledger.T0.plus(Duration.ofDays(1)), Instant.now()));
		jdbc.update("UPDATE expenses SET event_id = ? WHERE id = ?", event.getId(), expense.getId());
	}

	@AfterEach
	void deleteIt() throws InterruptedException {
		otherThread.shutdown();
		otherThread.awaitTermination(10, TimeUnit.SECONDS);
		ledger.delete(jdbc);
		jdbc.update("DELETE FROM events WHERE id = ?", event.getId());
	}

	private int shares() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM shares WHERE expense_id = ?", Integer.class, expense.getId());
	}

	private boolean closedInTheDatabase() {
		return jdbc.queryForObject("SELECT is_closed FROM events WHERE id = ?", Boolean.class, event.getId());
	}

	private Expense load() {
		return expenses.findByUuidAndUserId(expense.getUuid(), currentUser.id()).orElseThrow();
	}

	private static void await(CountDownLatch latch) {
		try {
			assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
		}
		catch (InterruptedException ex) {
			throw new IllegalStateException(ex);
		}
	}

	@Test
	void checkThenWriteWithoutALockPutsAShareIntoAClosedEvent() throws Exception {
		CountDownLatch checked = new CountDownLatch(1);
		CountDownLatch closed = new CountDownLatch(1);

		Future<?> write = otherThread.submit(() -> tx.executeWithoutResult(status -> {
			Expense loaded = load();
			if (loaded.getEvent().isClosed()) { // a plain read: open
				throw new AppException(ErrorCode.EVENT_CLOSED);
			}
			checked.countDown();
			await(closed); // the close commits here
			loaded.addShare(newcomer, Money.of(50_000), Instant.now());
		}));

		await(checked);
		eventService.close(event.getUuid());
		closed.countDown();
		write.get(10, TimeUnit.SECONDS);

		assertThat(closedInTheDatabase()).isTrue();
		assertThat(shares()).isEqualTo(4); // 3 when it closed, 4 now
	}

	@Test
	void withTheLockTheCloseWaitsForTheWrite() throws Exception {
		CountDownLatch locked = new CountDownLatch(1);

		Future<?> write = otherThread.submit(() -> tx.executeWithoutResult(status -> {
			Expense loaded = load();
			locks.requireOpen(loaded.getEvent()); // SELECT ... FOR UPDATE: open, and now ours
			locked.countDown();
			sleep(500);
			loaded.addShare(newcomer, Money.of(50_000), Instant.now());
		}));

		await(locked);
		long started = System.nanoTime();
		eventService.close(event.getUuid()); // waits for the write to commit
		long waitedMillis = (System.nanoTime() - started) / 1_000_000;
		write.get(10, TimeUnit.SECONDS);

		assertThat(waitedMillis).isGreaterThan(300);
		assertThat(closedInTheDatabase()).isTrue();
		assertThat(shares()).isEqualTo(4); // the share went in before the close, as if one after the other
	}

	@Test
	void afterTheCloseTheAppRefusesTheWrite() {
		eventService.close(event.getUuid());

		assertThatExceptionOfType(AppException.class)
				.isThrownBy(() -> expenseService.addShare(expense.getUuid(),
						new CreateShareInput(newcomer.getUuid(), BigDecimal.valueOf(50_000), null)))
				.satisfies(ex -> assertThat(ex.code()).isEqualTo(ErrorCode.EVENT_CLOSED));
		assertThat(shares()).isEqualTo(3);
	}

	@Test
	void aLockOnARowChangedSinceThisTransactionReadItIsRefused() throws Exception {
		assertThat(jdbc.queryForObject("SELECT @@innodb_snapshot_isolation", Integer.class)).isEqualTo(1);
		CountDownLatch loaded = new CountDownLatch(1);
		CountDownLatch closed = new CountDownLatch(1);

		Future<?> write = otherThread.submit(() -> tx.executeWithoutResult(status -> {
			Expense expenseWithItsEvent = load(); // the first read: the event is open in this snapshot
			loaded.countDown();
			await(closed);
			locks.requireOpen(expenseWithItsEvent.getEvent()); // SELECT ... FOR UPDATE
		}));

		await(loaded);
		eventService.close(event.getUuid());
		closed.countDown();

		assertThatExceptionOfType(ExecutionException.class)
				.isThrownBy(() -> write.get(10, TimeUnit.SECONDS))
				.havingRootCause()
				.withMessageContaining("Record has changed since last read in table 'events'");
		assertThat(shares()).isEqualTo(3);
	}

	@Test
	void andTheApiAnswers409() throws Exception {
		CountDownLatch loaded = new CountDownLatch(1);
		CountDownLatch closed = new CountDownLatch(1);

		// The same interleaving, with the close in a transaction that read the event before another
		// one closed it: the request that loses gets 409, not 500.
		Future<?> firstClose = otherThread.submit(() -> {
			await(loaded);
			eventService.close(event.getUuid());
			closed.countDown();
		});
		MvcTestResult second = tx.execute(status -> {
			events.findById(event.getId()).orElseThrow(); // open, in this snapshot
			loaded.countDown();
			await(closed);
			MvcTestResult result = mvc.put().uri("/api/v1/events/{uuid}/close", event.getUuid()).exchange();
			// The request joined this transaction and failed, which marked it rollback-only (lesson 15):
			// roll it back on purpose instead of letting the commit throw.
			status.setRollbackOnly();
			return result;
		});
		firstClose.get(10, TimeUnit.SECONDS);

		assertThat(second).hasStatus(HttpStatus.CONFLICT).bodyJson().extractingPath("$.error.code").isEqualTo(1005);
	}

	@Test
	void aLockHeldTooLongIsA409AfterThreeSeconds() throws Exception {
		CountDownLatch locked = new CountDownLatch(1);

		Future<?> slow = otherThread.submit(() -> tx.executeWithoutResult(status -> {
			locks.lock(load().getEvent());
			locked.countDown();
			sleep(5000);
		}));

		await(locked);
		long started = System.nanoTime();
		assertThat(mvc.put().uri("/api/v1/events/{uuid}/close", event.getUuid()))
				.hasStatus(HttpStatus.CONFLICT)
				.bodyJson().extractingPath("$.error.code").isEqualTo(1005);
		long waitedMillis = (System.nanoTime() - started) / 1_000_000;
		slow.get(10, TimeUnit.SECONDS);

		assertThat(waitedMillis).isBetween(2500L, 4500L);
		assertThat(closedInTheDatabase()).isFalse();
	}

	@Test
	void twoEditsFromTheSameVersionCannotBothWin() {
		Event first = events.findById(event.getId()).orElseThrow(); // two copies, both version 0
		Event second = events.findById(event.getId()).orElseThrow();

		first.change("Trip to Hue", null, first.getStartDate(), first.getEndDate());
		events.save(first); // UPDATE ... WHERE id = ? AND version = 0: done, version 1

		second.change("Trip to Da Nang", null, second.getStartDate(), second.getEndDate());
		assertThatExceptionOfType(ObjectOptimisticLockingFailureException.class)
				.isThrownBy(() -> events.save(second));
		assertThat(jdbc.queryForObject("SELECT name FROM events WHERE id = ?", String.class, event.getId()))
				.isEqualTo("Trip to Hue");
	}

	private static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		}
		catch (InterruptedException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
