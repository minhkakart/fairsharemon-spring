package io.github.minhkakart.fairsharemon.lesson07;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import io.github.minhkakart.fairsharemon.expense.CreateExpenseRequest;
import io.github.minhkakart.fairsharemon.expense.CreateShareInput;
import io.github.minhkakart.fairsharemon.money.Money;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.Digits;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Calls the Validator by hand: no Spring, no HTTP, just the constraints on the records. */
class ExpenseRequestValidationTest {

	private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();

	private static final Validator VALIDATOR = FACTORY.getValidator();

	@AfterAll
	static void close() {
		FACTORY.close();
	}

	private static CreateShareInput share(String member, String amount) {
		return new CreateShareInput(member, new BigDecimal(amount), null);
	}

	private static CreateExpenseRequest expense(CreateShareInput... shares) {
		return new CreateExpenseRequest("Lunch", null, OffsetDateTime.parse("2026-11-20T12:00:00+07:00"), null, null,
				null, Arrays.asList(shares), null);
	}

	private static <T> List<String> violations(T request) {
		Set<ConstraintViolation<T>> found = VALIDATOR.validate(request);
		return found.stream().map(v -> v.getPropertyPath() + ": " + v.getMessage()).sorted().toList();
	}

	@Test
	void aWellFormedExpenseHasNoViolations() {
		assertThat(violations(expense(share("lan", "60000"), share("huy", "40000")))).isEmpty();
	}

	@Test
	void aBadShareIsReportedWithItsIndex() {
		assertThat(violations(expense(share("lan", "60000"), share("huy", "-1"))))
				.containsExactly("shares[1].amount: must be a whole number of dong, 0 or more");
	}

	@Test
	void anAmountWithDongFractionsIsRejected() {
		assertThat(violations(expense(share("lan", "50000.5"))))
				.containsExactly("shares[0].amount: must be a whole number of dong, 0 or more");
	}

	@Test
	void trailingZerosAfterThePointAreAccepted() {
		assertThat(violations(expense(share("lan", "50000.00")))).isEmpty();
	}

	// What I tried first: the built-in constraint for "no decimals".
	record WithDigits(@Digits(integer = 16, fraction = 0) BigDecimal amount) {
	}

	@Test
	void digitsWithNoFractionRejectsAWholeNumberWrittenWithTrailingZeros() {
		assertThat(violations(new WithDigits(new BigDecimal("50000.00"))))
				.containsExactly("amount: numeric value out of bounds (<16 digits>.<0 digits> expected)");
		assertThat(new Money(new BigDecimal("50000.00"))).isEqualTo(Money.of(50_000));
	}

	@Test
	void vndAmountAndMoneyAgree() {
		for (String value : List.of("0", "50000", "50000.00", "5E+4", "50000.5", "0.001", "-1", "-0.00")) {
			BigDecimal amount = new BigDecimal(value);
			boolean moneyAccepts;
			try {
				new Money(amount);
				moneyAccepts = true;
			}
			catch (RuntimeException ex) {
				moneyAccepts = false;
			}
			assertThat(Money.isValidAmount(amount)).as(value).isEqualTo(moneyAccepts);
		}
	}

	@Test
	void theSameMemberTwiceIsRejectedByTheCustomConstraint() {
		assertThat(violations(expense(share("lan", "1000"), share("lan", "2000"))))
				.containsExactly("shares: each member can have only one share");
	}

	@Test
	void aNullShareIsRejected() {
		assertThat(violations(expense(share("lan", "1000"), null)))
				.containsExactly("shares[1].<list element>: must not be null");
	}

	@Test
	void noSharesAtAllIsAllowed() {
		assertThat(violations(new CreateExpenseRequest("Lunch", null, OffsetDateTime.now(), null, null, null, null,
				null))).isEmpty();
	}

	// The same list without @Valid on the element type.
	record LooseRequest(List<CreateShareInput> shares) {
	}

	@Test
	void withoutValidTheSharesAreNotCheckedAtAll() {
		assertThat(violations(new LooseRequest(List.of(share("", "-1"))))).isEmpty();
	}

}
