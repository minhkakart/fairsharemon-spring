package io.github.minhkakart.fairsharemon.event;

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
@RequestMapping("/api/v{version}/events")
public class EventController {

	private final EventService events;

	public EventController(EventService events) {
		this.events = events;
	}

	@GetMapping
	public List<EventResponse> list(@RequestParam(required = false) Boolean closed) {
		return events.list(closed);
	}

	@GetMapping("/{uuid}")
	public EventResponse get(@PathVariable String uuid) {
		return events.get(uuid);
	}

	@PostMapping
	@ApiResponse(responseCode = "201", description = "Created; Location points to the new event")
	public ResponseEntity<EventResponse> create(@Valid @RequestBody EventRequest request) {
		EventResponse created = events.create(request);
		return ResponseEntity.created(URI.create("/api/v1/events/" + created.uuid())).body(created);
	}

	// Closed: 9001. New dates that leave an assigned expense outside: 9003. Edited by someone
	// else at the same moment: 409 with code 1005.
	@PutMapping("/{uuid}")
	public EventResponse update(@PathVariable String uuid, @Valid @RequestBody EventRequest request) {
		return events.update(uuid, request);
	}

	@PutMapping("/{uuid}/close")
	public EventResponse close(@PathVariable String uuid) {
		return events.close(uuid);
	}

	@DeleteMapping("/{uuid}")
	@ApiResponse(responseCode = "204", description = "Deleted; its expenses stay, without an event")
	public ResponseEntity<Void> delete(@PathVariable String uuid) {
		events.delete(uuid);
		return ResponseEntity.noContent().build();
	}

}
