package com.heartbeat.metrics;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import com.heartbeat.TestcontainersConfiguration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LatestCheckResultsIT {

	private static final AtomicLong GITHUB_IDS = new AtomicLong(1);

	private final MockMvc mvc;

	private final JdbcClient jdbc;

	private record Tenant(UUID org, UUID member, UUID monitor) {
	}

	@Autowired
	LatestCheckResultsIT(MockMvc mvc, JdbcClient jdbc) {
		this.mvc = mvc;
		this.jdbc = jdbc;
	}

	@Test
	void latest_severalResults_returnsTheNewest() throws Exception {
		Tenant tenant = newTenant();
		result(tenant.monitor(), Duration.ofMinutes(2), true);
		result(tenant.monitor(), Duration.ofMinutes(1), false);

		latest(tenant.org(), tenant.member()).andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)))
			.andExpect(jsonPath("$[0].monitorId").value(tenant.monitor().toString()))
			.andExpect(jsonPath("$[0].success").value(false));
	}

	@Test
	void latest_severalRegions_returnsTheNewestOfEach() throws Exception {
		Tenant tenant = newTenant();
		result(tenant.monitor(), "eu-west", Duration.ofMinutes(2), false);
		result(tenant.monitor(), "eu-west", Duration.ofMinutes(1), true);
		result(tenant.monitor(), "us-east", Duration.ofMinutes(2), false);

		latest(tenant.org(), tenant.member()).andExpect(jsonPath("$[*].region", contains("eu-west", "us-east")))
			.andExpect(jsonPath("$[*].success", contains(true, false)));
	}

	@Test
	void latest_onlyOldResults_returnsNothing() throws Exception {
		Tenant tenant = newTenant();
		result(tenant.monitor(), Duration.ofDays(2), true);

		latest(tenant.org(), tenant.member()).andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void latest_otherTenants_areNeitherVisibleNorIncluded() throws Exception {
		Tenant mine = newTenant();
		Tenant theirs = newTenant();
		result(theirs.monitor(), Duration.ofMinutes(1), true);

		latest(mine.org(), mine.member()).andExpect(jsonPath("$", hasSize(0)));
		latest(theirs.org(), mine.member()).andExpect(status().isNotFound());
	}

	private ResultActions latest(UUID org, UUID user) throws Exception {
		return mvc.perform(get("/api/v1/orgs/{org}/latest-check-results", org)
			.with(jwt().jwt(token -> token.subject(user.toString()))));
	}

	private void result(UUID monitor, Duration age, boolean success) {
		result(monitor, "local", age, success);
	}

	private void result(UUID monitor, String region, Duration age, boolean success) {
		jdbc.sql("""
				INSERT INTO check_results (time, monitor_id, region, success, status_code, response_time_ms)
				VALUES (:time, :monitor, :region, :success, 200, 20)
				""")
			.param("time", Instant.now().minus(age).atOffset(ZoneOffset.UTC))
			.param("monitor", monitor)
			.param("region", region)
			.param("success", success)
			.update();
	}

	private Tenant newTenant() {
		UUID org = insert("INSERT INTO organizations (name, slug) VALUES ('Org', ?) RETURNING id",
				UUID.randomUUID().toString());
		UUID user = insert("INSERT INTO users (github_id) VALUES (?) RETURNING id", GITHUB_IDS.incrementAndGet());
		insert("INSERT INTO memberships (org_id, user_id, role) VALUES (?, ?, 'MEMBER') RETURNING user_id", org, user);
		UUID monitor = insert("""
				INSERT INTO monitors (org_id, name, type, target, interval_seconds, timeout_ms, expected_status, enabled)
				VALUES (?, 'Site', 'HTTP', 'https://example.com', 60, 5000, 200, true) RETURNING id
				""", org);
		return new Tenant(org, user, monitor);
	}

	private UUID insert(String sql, Object... params) {
		return jdbc.sql(sql).params(params).query(UUID.class).single();
	}

}
