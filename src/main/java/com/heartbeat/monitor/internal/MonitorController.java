package com.heartbeat.monitor.internal;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.heartbeat.account.api.CurrentUserId;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orgs/{orgId}/monitors")
class MonitorController {

	private final MonitorService monitors;

	MonitorController(MonitorService monitors) {
		this.monitors = monitors;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	MonitorResponse create(@PathVariable UUID orgId, @CurrentUserId UUID userId,
			@Valid @RequestBody MonitorRequest request) {
		return MonitorResponse.from(monitors.create(orgId, userId, request.toSettings()));
	}

	@GetMapping
	List<MonitorResponse> list(@PathVariable UUID orgId, @CurrentUserId UUID userId) {
		return monitors.list(orgId, userId).stream().map(MonitorResponse::from).toList();
	}

	@GetMapping("/{monitorId}")
	MonitorResponse get(@PathVariable UUID orgId, @PathVariable UUID monitorId, @CurrentUserId UUID userId) {
		return MonitorResponse.from(monitors.get(orgId, userId, monitorId));
	}

	@PutMapping("/{monitorId}")
	MonitorResponse update(@PathVariable UUID orgId, @PathVariable UUID monitorId, @CurrentUserId UUID userId,
			@Valid @RequestBody MonitorRequest request) {
		return MonitorResponse.from(monitors.update(orgId, userId, monitorId, request.toSettings()));
	}

	@DeleteMapping("/{monitorId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable UUID orgId, @PathVariable UUID monitorId, @CurrentUserId UUID userId) {
		monitors.delete(orgId, userId, monitorId);
	}

	/** Uses wrapper types so that a missing number is reported instead of silently becoming 0. */
	record MonitorRequest(@NotBlank @Size(max = 100) String name, @NotNull MonitorType type,
			@NotBlank @Size(max = 2048) String target, @NotNull Integer intervalSeconds,
			@NotNull @Min(1000) @Max(20_000) Integer timeoutMs, @NotNull @Min(200) @Max(599) Integer expectedStatus,
			@NotNull Boolean enabled) {

		MonitorSettings toSettings() {
			return new MonitorSettings(name, type, target, intervalSeconds, timeoutMs, expectedStatus, enabled);
		}

	}

	record MonitorResponse(UUID id, String name, MonitorType type, String target, int intervalSeconds, int timeoutMs,
			int expectedStatus, boolean enabled) {

		static MonitorResponse from(Monitor monitor) {
			MonitorSettings settings = monitor.getSettings();
			return new MonitorResponse(monitor.getId(), settings.name(), settings.type(), settings.target(),
					settings.intervalSeconds(), settings.timeoutMs(), settings.expectedStatus(), settings.enabled());
		}

	}

}
