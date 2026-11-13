package io.github.minhkakart.fairsharemon.member;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateMemberRequest(@NotBlank @Size(max = Member.NAME_MAX_LENGTH) String name) {
}
