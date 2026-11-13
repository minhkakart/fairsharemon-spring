package io.github.minhkakart.fairsharemon.member;

import java.time.Instant;

/** What the API returns for a member. The JSON field names are part of the contract. */
public record MemberResponse(
		String uuid,
		String name,
		boolean isOwnerRepresentative,
		boolean isDeleted,
		Instant createdAt) {

	public static MemberResponse from(Member member) {
		return new MemberResponse(member.uuid(), member.name(), member.ownerRepresentative(), member.deleted(),
				member.createdAt());
	}

}
