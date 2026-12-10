package io.github.minhkakart.fairsharemon.member;

import java.net.URI;
import java.util.List;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v{version}/members")
public class MemberController {

	private final MemberService members;

	public MemberController(MemberService members) {
		this.members = members;
	}

	// A plain boolean @RequestParam is required by default: without defaultValue, a request
	// that leaves it out gets 400.
	@GetMapping
	public List<MemberResponse> list(@RequestParam(defaultValue = "false") boolean includeDeleted) {
		return members.list(includeDeleted).stream().map(MemberResponse::from).toList();
	}

	// An unknown uuid throws in the service; ApiExceptionHandler answers 404 with code 3000.
	@GetMapping("/{uuid}")
	public MemberResponse get(@PathVariable String uuid) {
		return MemberResponse.from(members.get(uuid));
	}

	// springdoc can't see the 201 inside ResponseEntity.created(...), so it is declared here.
	@PostMapping
	@ApiResponse(responseCode = "201", description = "Created; Location points to the new member")
	public ResponseEntity<MemberResponse> create(@Valid @RequestBody CreateMemberRequest request) {
		MemberResponse created = MemberResponse.from(members.create(request.name()));
		return ResponseEntity.created(URI.create("/api/v1/members/" + created.uuid())).body(created);
	}

	@PutMapping("/{uuid}")
	public MemberResponse rename(@PathVariable String uuid, @Valid @RequestBody UpdateMemberRequest request) {
		return MemberResponse.from(members.rename(uuid, request.name()));
	}

	// Soft delete. The ledger owner: 400 with code 3001.
	@DeleteMapping("/{uuid}")
	@ApiResponse(responseCode = "204", description = "Deleted")
	public ResponseEntity<Void> delete(@PathVariable String uuid) {
		members.delete(uuid);
		return ResponseEntity.noContent().build();
	}

}
