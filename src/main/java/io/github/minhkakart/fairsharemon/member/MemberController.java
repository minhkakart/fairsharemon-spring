package io.github.minhkakart.fairsharemon.member;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/members")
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

	// ResponseEntity.of turns an empty Optional into 404. Returning null would be 200 with no body.
	@GetMapping("/{uuid}")
	public ResponseEntity<MemberResponse> get(@PathVariable String uuid) {
		return ResponseEntity.of(members.get(uuid).map(MemberResponse::from));
	}

	@PostMapping
	public ResponseEntity<MemberResponse> create(@Valid @RequestBody CreateMemberRequest request) {
		MemberResponse created = MemberResponse.from(members.create(request.name()));
		return ResponseEntity.created(URI.create("/api/v1/members/" + created.uuid())).body(created);
	}

	@PutMapping("/{uuid}")
	public ResponseEntity<MemberResponse> rename(@PathVariable String uuid, @Valid @RequestBody UpdateMemberRequest request) {
		return ResponseEntity.of(members.rename(uuid, request.name()).map(MemberResponse::from));
	}

}
