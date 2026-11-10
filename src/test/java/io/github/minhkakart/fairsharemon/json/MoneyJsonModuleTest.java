package io.github.minhkakart.fairsharemon.json;

import io.github.minhkakart.fairsharemon.money.Money;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class MoneyJsonModuleTest {

	record Line(String note, Money price) {
	}

	@Autowired
	JsonMapper mapper;

	@Test
	void moneyIsWrittenAsABareNumber() {
		assertThat(mapper.writeValueAsString(Money.of(50_000))).isEqualTo("50000");
		assertThat(mapper.writeValueAsString(new Line("lunch", Money.of(50_000))))
				.isEqualTo("{\"note\":\"lunch\",\"price\":50000}");
	}

	@Test
	void aBareNumberIsReadBackAsMoney() {
		assertThat(mapper.readValue("{\"note\":\"lunch\",\"price\":50000}", Line.class))
				.isEqualTo(new Line("lunch", Money.of(50_000)));
	}

}
