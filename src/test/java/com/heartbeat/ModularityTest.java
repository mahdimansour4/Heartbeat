package com.heartbeat;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTest {

	private final ApplicationModules modules = ApplicationModules.of(HeartbeatApplication.class);

	@Test
	void moduleBoundaries_currentCodebase_areRespected() {
		modules.verify();
	}

	@Test
	void modules_currentCodebase_matchTheDocumentedArchitecture() {
		assertThat(modules.stream().map(module -> module.getIdentifier().toString()))
			.containsExactlyInAnyOrder("account", "monitor", "scheduler", "checker", "incident", "alerting",
					"statuspage", "metrics", "shared");
	}

}
