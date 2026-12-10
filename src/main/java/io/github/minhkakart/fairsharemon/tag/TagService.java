package io.github.minhkakart.fairsharemon.tag;

import java.time.Clock;
import java.util.List;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TagService {

	private final TagRepository tags;

	private final CurrentUser currentUser;

	private final Clock clock;

	public TagService(TagRepository tags, CurrentUser currentUser, Clock clock) {
		this.tags = tags;
		this.currentUser = currentUser;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<Tag> list(boolean includeDeleted) {
		long userId = currentUser.id();
		return includeDeleted ? tags.findByUserIdOrderByNameAsc(userId)
				: tags.findByUserIdAndDeletedFalseOrderByNameAsc(userId);
	}

	@Transactional(readOnly = true)
	public Tag get(String uuid) {
		return tags.findByUuidAndUserId(uuid, currentUser.id())
				.orElseThrow(() -> new AppException(ErrorCode.TAG_NOT_FOUND));
	}

	/**
	 * A name already in use: 5001. A name that belonged to a deleted tag: that tag comes back, with
	 * its uuid, so filtering by it shows its old expenses too. Otherwise a new tag.
	 */
	public Tag create(TagRequest request) {
		long userId = currentUser.id();
		String name = request.name().strip();
		if (tags.existsByUserIdAndNameAndDeletedFalse(userId, name)) {
			throw new AppException(ErrorCode.TAG_NAME_DUPLICATE);
		}
		return tags.findFirstByUserIdAndNameAndDeletedTrueOrderByIdDesc(userId, name)
				.map(deleted -> {
					deleted.reactivate(name);
					return deleted;
				})
				.orElseGet(() -> tags.save(new Tag(userId, name, clock.instant())));
	}

	public Tag rename(String uuid, TagRequest request) {
		Tag tag = active(uuid);
		String name = request.name().strip();
		if (tags.existsByUserIdAndNameAndDeletedFalseAndIdNot(tag.getUserId(), name, tag.getId())) {
			throw new AppException(ErrorCode.TAG_NAME_DUPLICATE);
		}
		tag.rename(name);
		return tag;
	}

	public void delete(String uuid) {
		active(uuid).markDeleted();
	}

	private Tag active(String uuid) {
		return tags.findByUuidAndUserIdAndDeletedFalse(uuid, currentUser.id())
				.orElseThrow(() -> new AppException(ErrorCode.TAG_NOT_FOUND));
	}

}
