package io.github.minhkakart.fairsharemon.lesson07;

import java.math.BigDecimal;

import io.github.minhkakart.fairsharemon.expense.VndAmount;
import io.github.minhkakart.fairsharemon.money.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The same bad amount, sent to a request that holds Money and to one that holds a BigDecimal with
 * constraints. Both answer 400, but only one of them knows which field was wrong.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(WhereTheAmountFailsTest.ShareController.class)
class WhereTheAmountFailsTest {

	record ShareWithMoney(String memberUuid, Money amount) {
	}

	record ShareWithBigDecimal(String memberUuid,
			@NotNull @VndAmount BigDecimal amount) {
	}

	@RestController
	static class ShareController {

		@PostMapping("/lesson07/money")
		String money(@Valid @RequestBody ShareWithMoney share) {
			return "ok";
		}

		@PostMapping("/lesson07/big-decimal")
		String bigDecimal(@Valid @RequestBody ShareWithBigDecimal share) {
			return "ok";
		}

	}

	@Autowired
	MockMvcTester mvc;

	private MvcTestResult post(String uri, String amount) {
		return mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON)
				.content("{\"memberUuid\":\"lan\",\"amount\":" + amount + "}")
				.exchange();
	}

	@Test
	void aNegativeMoneyFailsWhileTheJsonIsBeingRead() {
		MvcTestResult result = post("/lesson07/money", "-5000");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result.getMvcResult().getResolvedException()).isInstanceOf(HttpMessageNotReadableException.class);
	}

	@Test
	void aNegativeBigDecimalFailsValidationOnTheAmountField() {
		MvcTestResult result = post("/lesson07/big-decimal", "-5000");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result.getMvcResult().getResolvedException()).isInstanceOfSatisfying(MethodArgumentNotValidException.class,
				ex -> assertThat(ex.getBindingResult().getFieldError().getField()).isEqualTo("amount"));
	}

	@Test
	void halfADongIsTheSameStory() {
		assertThat(post("/lesson07/money", "50000.5").getMvcResult().getResolvedException())
				.isInstanceOf(HttpMessageNotReadableException.class);
		assertThat(post("/lesson07/big-decimal", "50000.5").getMvcResult().getResolvedException())
				.isInstanceOf(MethodArgumentNotValidException.class);
	}

	@Test
	void aGoodAmountPassesBoth() {
		assertThat(post("/lesson07/money", "50000")).hasStatusOk();
		assertThat(post("/lesson07/big-decimal", "50000")).hasStatusOk();
	}

}
