package io.github.minhkakart.fairsharemon.tag;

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
@RequestMapping("/api/v{version}/tags")
public class TagController {

	private final TagService tags;

	public TagController(TagService tags) {
		this.tags = tags;
	}

	@GetMapping
	public List<TagResponse> list(@RequestParam(defaultValue = "false") boolean includeDeleted) {
		return tags.list(includeDeleted).stream().map(TagResponse::from).toList();
	}

	@GetMapping("/{uuid}")
	public TagResponse get(@PathVariable String uuid) {
		return TagResponse.from(tags.get(uuid));
	}

	// 201 for a new tag and for a deleted one brought back: either way the client has a tag now.
	@PostMapping
	@ApiResponse(responseCode = "201", description = "Created, or a deleted tag with this name brought back")
	public ResponseEntity<TagResponse> create(@Valid @RequestBody TagRequest request) {
		TagResponse created = TagResponse.from(tags.create(request));
		return ResponseEntity.created(URI.create("/api/v1/tags/" + created.uuid())).body(created);
	}

	@PutMapping("/{uuid}")
	public TagResponse rename(@PathVariable String uuid, @Valid @RequestBody TagRequest request) {
		return TagResponse.from(tags.rename(uuid, request));
	}

	@DeleteMapping("/{uuid}")
	@ApiResponse(responseCode = "204", description = "Deleted")
	public ResponseEntity<Void> delete(@PathVariable String uuid) {
		tags.delete(uuid);
		return ResponseEntity.noContent().build();
	}

}
