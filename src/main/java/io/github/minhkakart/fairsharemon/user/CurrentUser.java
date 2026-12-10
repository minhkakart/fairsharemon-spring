package io.github.minhkakart.fairsharemon.user;

/**
 * Who is making the request. Services ask this instead of taking a user id as a parameter, so
 * that no controller can pass the wrong one. Until Part 4 the answer is always the demo user
 * ({@link DemoCurrentUser}); Spring Security will provide the real one.
 */
public interface CurrentUser {

	long id();

}
