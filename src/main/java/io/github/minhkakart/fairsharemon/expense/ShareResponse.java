package io.github.minhkakart.fairsharemon.expense;

import java.time.Instant;

import io.github.minhkakart.fairsharemon.member.MemberResponse;
import io.github.minhkakart.fairsharemon.money.Money;

public record ShareResponse(
		String uuid,
		MemberResponse member,
		Money amount,
		String note,
		boolean isSettled,
		Instant settledAt,
		Instant createdAt) {

	public static ShareResponse from(Share share) {
		return new ShareResponse(share.getUuid(), MemberResponse.from(share.getMember()), share.getAmount(),
				share.getNote(), share.isSettled(), share.getSettledAt(), share.getCreatedAt());
	}

}
