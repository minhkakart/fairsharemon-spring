package io.github.minhkakart.fairsharemon.category;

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
@RequestMapping("/api/v{version}/categories")
public class CategoryController {

	private final CategoryService categories;

	public CategoryController(CategoryService categories) {
		this.categories = categories;
	}

	@GetMapping
	public List<CategoryResponse> list(@RequestParam(defaultValue = "false") boolean includeDeleted) {
		return categories.list(includeDeleted).stream().map(CategoryResponse::from).toList();
	}

	@GetMapping("/{uuid}")
	public CategoryResponse get(@PathVariable String uuid) {
		return CategoryResponse.from(categories.get(uuid));
	}

	@PostMapping
	@ApiResponse(responseCode = "201", description = "Created; Location points to the new category")
	public ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
		CategoryResponse created = CategoryResponse.from(categories.create(request));
		return ResponseEntity.created(URI.create("/api/v1/categories/" + created.uuid())).body(created);
	}

	@PutMapping("/{uuid}")
	public CategoryResponse update(@PathVariable String uuid, @Valid @RequestBody CategoryRequest request) {
		return CategoryResponse.from(categories.update(uuid, request));
	}

	@PutMapping("/{uuid}/default")
	public CategoryResponse makeDefault(@PathVariable String uuid) {
		return CategoryResponse.from(categories.makeDefault(uuid));
	}

	// Soft delete: old expenses keep showing the category. The default one: 400 with code 4002.
	@DeleteMapping("/{uuid}")
	@ApiResponse(responseCode = "204", description = "Deleted")
	public ResponseEntity<Void> delete(@PathVariable String uuid) {
		categories.delete(uuid);
		return ResponseEntity.noContent().build();
	}

}
