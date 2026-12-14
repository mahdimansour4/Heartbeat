package com.heartbeat.account.internal.org;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orgs")
class OrganizationController {

	private final OrganizationService organizations;

	OrganizationController(OrganizationService organizations) {
		this.organizations = organizations;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	OrganizationResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateOrganizationRequest request) {
		return OrganizationResponse.from(organizations.create(userId(jwt), request.name(), request.slug()));
	}

	@GetMapping
	List<OrganizationResponse> list(@AuthenticationPrincipal Jwt jwt) {
		return organizations.listFor(userId(jwt)).stream().map(OrganizationResponse::from).toList();
	}

	@GetMapping("/{orgId}")
	OrganizationResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orgId) {
		return OrganizationResponse.from(organizations.get(orgId, userId(jwt)));
	}

	private static UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}

	record CreateOrganizationRequest(@NotBlank @Size(max = 100) String name,
			@NotNull @Size(min = 3, max = 40) @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*",
					message = "must be lowercase letters, digits and single hyphens") String slug) {
	}

	record OrganizationResponse(UUID id, String name, String slug, Plan plan, Role role) {

		static OrganizationResponse from(OrganizationView view) {
			return new OrganizationResponse(view.id(), view.name(), view.slug(), view.plan(), view.role());
		}

	}

}
