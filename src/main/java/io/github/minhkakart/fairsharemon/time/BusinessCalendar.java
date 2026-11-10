package io.github.minhkakart.fairsharemon.time;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Answers "which day is it?" for the people using the app. It holds no state of its own:
 * the only things it keeps are the shared, immutable Clock and zone it was given.
 */
public class BusinessCalendar {

	private final Clock clock;

	private final ZoneId zone;

	public BusinessCalendar(Clock clock, ZoneId zone) {
		this.clock = clock;
		this.zone = zone;
	}

	public LocalDate today() {
		return LocalDate.now(clock.withZone(zone));
	}

}
