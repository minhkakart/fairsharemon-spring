package io.github.minhkakart.fairsharemon.tag;

import java.time.Instant;

public record TagResponse(String uuid, String name, boolean isDeleted, Instant createdAt) {

	public static TagResponse from(Tag tag) {
		return new TagResponse(tag.getUuid(), tag.getName(), tag.isDeleted(), tag.getCreatedAt());
	}

}
