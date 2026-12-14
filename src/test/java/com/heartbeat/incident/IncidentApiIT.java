package com.heartbeat.incident;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import com.heartbeat.RabbitContainerConfiguration;
import com.heartbeat.TestcontainersConfiguration;

import org.junit.jupiter.api.BeforeEach;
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
@Import({ TestcontainersConfiguration.class, RabbitContainerConfiguration.class })
class IncidentApiIT {

	private static final AtomicLong GITHUB_IDS = new AtomicLong(1);

	private final MockMvc mvc;

	private final JdbcClient jdbc;

	private UUID org;

	private UUID member;

	private UUID resolved;

	private UUID open;

	@Autowired
	IncidentApiIT(MockMvc mvc, JdbcClient jdbc) {
		this.mvc = mvc;
		this.jdbc = jdbc;
	}

	@BeforeEach
	void createIncidents() {
		org = newOrg();
		member = newMember(org);
		UUID monitor = insert("""
				INSERT INTO monitors (org_id, name, type, target, interval_seconds, timeout_ms, expected_status, enabled)
				VALUES (?, 'Site', 'HTTP', 'https://example.com', 60, 5000, 200, true) RETURNING id
				""", org);
		resolved = insert("""
				INSERT INTO incidents (org_id, monitor_id, started_at, resolved_at, cause)
				VALUES (?, ?, now() - interval '2 hours', now() - interval '1 hour', 'Old') RETURNING id
				""", org, monitor);
		open = insert("""
				INSERT INTO incidents (org_id, monitor_id, started_at, cause)
				VALUES (?, ?, now() - interval '1 minute', 'New') RETURNING id
				""", org, monitor);
		insert("""
				INSERT INTO incident_events (incident_id, type, region, message, occurred_at)
				VALUES (?, 'REGION_DOWN', 'eu-west', 'Connection failed', now()) RETURNING id
				""", open);
		insert("""
				INSERT INTO incident_events (incident_id, type, message, occurred_at)
				VALUES (?, 'OPENED', 'New', now() - interval '1 minute') RETURNING id
				""", open);
	}

	@Test
	void list_member_seesNewestFirst() throws Exception {
		as(member, "/api/v1/orgs/{org}/incidents", org).andExpect(status().isOk())
			.andExpect(jsonPath("$[*].id", contains(open.toString(), resolved.toString())));
	}

	@Test
	void list_openOnly_leavesOutResolvedOnes() throws Exception {
		as(member, "/api/v1/orgs/{org}/incidents?open=true", org)
			.andExpect(jsonPath("$[*].id", contains(open.toString())));
	}

	@Test
	void get_member_seesTheTimelineInOrder() throws Exception {
		as(member, "/api/v1/orgs/{org}/incidents/{id}", org, open).andExpect(status().isOk())
			.andExpect(jsonPath("$.incident.cause").value("New"))
			.andExpect(jsonPath("$.events[*].type", contains("OPENED", "REGION_DOWN")))
			.andExpect(jsonPath("$.events[1].region").value("eu-west"));
	}

	@Test
	void otherTenants_cannotSeeIncidents() throws Exception {
		UUID otherOrg = newOrg();
		UUID outsider = newMember(otherOrg);

		as(outsider, "/api/v1/orgs/{org}/incidents", org).andExpect(status().isNotFound());
		as(outsider, "/api/v1/orgs/{org}/incidents/{id}", org, open).andExpect(status().isNotFound());
		as(outsider, "/api/v1/orgs/{org}/incidents/{id}", otherOrg, open).andExpect(status().isNotFound());
		as(outsider, "/api/v1/orgs/{org}/incidents", otherOrg).andExpect(jsonPath("$", hasSize(0)));
	}

	private ResultActions as(UUID user, String url, Object... variables) throws Exception {
		return mvc.perform(get(url, variables).with(jwt().jwt(token -> token.subject(user.toString()))));
	}

	private UUID newOrg() {
		return insert("INSERT INTO organizations (name, slug) VALUES ('Org', ?) RETURNING id",
				UUID.randomUUID().toString());
	}

	private UUID newMember(UUID orgId) {
		UUID user = insert("INSERT INTO users (github_id) VALUES (?) RETURNING id", GITHUB_IDS.incrementAndGet());
		return insert("INSERT INTO memberships (org_id, user_id, role) VALUES (?, ?, 'MEMBER') RETURNING user_id",
				orgId, user);
	}

	private UUID insert(String sql, Object... params) {
		return jdbc.sql(sql).params(params).query(UUID.class).single();
	}

}
