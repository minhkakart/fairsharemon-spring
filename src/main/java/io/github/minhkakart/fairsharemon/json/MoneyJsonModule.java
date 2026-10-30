package io.github.minhkakart.fairsharemon.json;

import io.github.minhkakart.fairsharemon.money.Money;
import org.springframework.stereotype.Component;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

/**
 * Writes {@link Money} as a bare JSON number (50000) instead of {"amount":50000}.
 * Spring Boot's JsonMapper picks up every JacksonModule bean on its own.
 */
@Component
public class MoneyJsonModule extends SimpleModule {

	public MoneyJsonModule() {
		super("MoneyJsonModule");
		addSerializer(Money.class, new MoneySerializer());
		addDeserializer(Money.class, new MoneyDeserializer());
	}

	static class MoneySerializer extends ValueSerializer<Money> {

		@Override
		public void serialize(Money value, JsonGenerator gen, SerializationContext ctxt) {
			gen.writeNumber(value.amount());
		}

	}

	static class MoneyDeserializer extends ValueDeserializer<Money> {

		@Override
		public Money deserialize(JsonParser p, DeserializationContext ctxt) {
			return new Money(p.getDecimalValue());
		}

	}

}
