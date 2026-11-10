package io.github.minhkakart.fairsharemon.time;

import java.time.Clock;

import io.github.minhkakart.fairsharemon.config.AppProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfig {

	@Bean
	public Clock clock() {
		return Clock.systemUTC();
	}

	@Bean
	public BusinessCalendar businessCalendar(Clock clock, AppProperties properties) {
		return new BusinessCalendar(clock, properties.businessZone());
	}

}
