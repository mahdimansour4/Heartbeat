package com.heartbeat.metrics.internal;

import java.util.List;
import java.util.UUID;

import com.heartbeat.account.api.CurrentUserId;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CheckResultController {

	private final CheckResultService results;

	CheckResultController(CheckResultService results) {
		this.results = results;
	}

	/** The newest result of each monitor from each region. Monitors without a recent one are left out. */
	@GetMapping("/api/v1/orgs/{orgId}/latest-check-results")
	List<LatestCheckResult> latest(@PathVariable UUID orgId, @CurrentUserId UUID userId) {
		return results.latest(orgId, userId);
	}

}
