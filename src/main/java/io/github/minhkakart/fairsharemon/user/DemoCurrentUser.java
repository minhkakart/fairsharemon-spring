package io.github.minhkakart.fairsharemon.user;

import org.springframework.stereotype.Component;

/**
 * Every request acts as the demo user until there is a login (Part 4). The id is looked up on
 * first use, not at startup, so a context that never touches members does not need the row.
 */
@Component
public class DemoCurrentUser implements CurrentUser {

	public static final String USERNAME = "demo";

	private final UserRepository users;

	private volatile Long id;

	public DemoCurrentUser(UserRepository users) {
		this.users = users;
	}

	@Override
	public long id() {
		Long cached = id;
		if (cached == null) {
			cached = users.findByUsername(USERNAME)
					.map(User::getId)
					.orElseThrow(() -> new IllegalStateException(
							"There is no user '" + USERNAME + "'. data.sql inserts it when the application starts."));
			id = cached;
		}
		return cached;
	}

}
