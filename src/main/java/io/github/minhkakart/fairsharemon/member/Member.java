package io.github.minhkakart.fairsharemon.member;

import java.time.Instant;

/**
 * A person in the ledger. Members have no account of their own: the ledger owner names and
 * manages them. Immutable, so the repository can hand the same instance to several requests.
 */
public record Member(
		String uuid,
		String name,
		boolean ownerRepresentative,
		boolean deleted,
		Instant createdAt) {

	public static final int NAME_MAX_LENGTH = 100;

	public Member withName(String newName) {
		return new Member(uuid, newName, ownerRepresentative, deleted, createdAt);
	}

}
