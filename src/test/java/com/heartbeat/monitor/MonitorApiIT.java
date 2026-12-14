package com.heartbeat.monitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.InetAddress;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import com.heartbeat.TestcontainersConfiguration;
import com.heartbeat.monitor.api.MonitorReconfigured;
import com.heartbeat.shared.net.HostResolver;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.json.JsonMapper;

@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@RecordApplicationEvents
class MonitorApiIT {

	private static final AtomicLong GITHUB_IDS = new AtomicLong(1);

	private final MockMvc mvc;

	private final JdbcClient jdbc;

	@Autowired
	private ApplicationEvents events;

	@MockitoBean
	private HostResolver resolver;

	private UUID org;

	private UUID owner;

	@Autowired
	MonitorApiIT(MockMvc mvc, JdbcClient jdbc) {
		this.mvc = mvc;
		this.jdbc = jdbc;
	}

	@BeforeEach
	void createOrganization() throws Exception {
		given(resolver.resolve("example.com")).willReturn(new InetAddress[] { InetAddress.ofLiteral("1.1.1.1") });
		given(resolver.resolve("internal.example"))
			.willReturn(new InetAddress[] { InetAddress.ofLiteral("169.254.169.254") });
		org = newOrg();
		owner = newMember(org, "OWNER");
	}

	@Test
	void create_validMonitor_isReturnedAndListed() throws Exception {
		create(Map.of()).andExpect(status().isCreated())
			.andExpect(jsonPath("$.target").value("https://example.com/health"))
			.andExpect(jsonPath("$.intervalSeconds").value(60));

		as(owner, get("/api/v1/orgs/{org}/monitors", org)).andExpect(status().isOk())
			.andExpect(jsonPath("$[*].name", contains("Website")));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			target          | http://internal.example/latest/meta-data | must point to a public address
			target          | ftp://example.com                        | must start with http:// or https://
			target          | https://user:secret@example.com          | must not contain a username or password
			target          | https://example.com:99999                | must be a valid URL
			target          | https://exa mple.com                     | must be a valid URL
			intervalSeconds | 45                                       | must be 30, 60 or 300
			timeoutMs       | 999                                      | must be greater than or equal to 1000
			expectedStatus  | 600                                      | must be less than or equal to 599
			""")
	void create_invalidField_returns400NamingTheField(String field, String value, String message) throws Exception {
		create(Map.of(field, value)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors." + field).value(message));
	}

	@Test
	void update_owner_replacesTheSettings() throws Exception {
		String id = createdId();

		as(owner, put("/api/v1/orgs/{org}/monitors/{id}", org, id), Map.of("name", "Renamed", "enabled", false))
			.andExpect(status().isOk());

		as(owner, get("/api/v1/orgs/{org}/monitors/{id}", org, id)).andExpect(jsonPath("$.name").value("Renamed"))
			.andExpect(jsonPath("$.enabled").value(false));
	}

	@Test
	void update_onlyWhatIsChecked_countsAsReconfigured() throws Exception {
		String id = createdId();
		MockHttpServletRequestBuilder rename = put("/api/v1/orgs/{org}/monitors/{id}", org, id);
		as(owner, rename, Map.of("name", "Renamed", "intervalSeconds", 30)).andExpect(status().isOk());
		assertThat(events.stream(MonitorReconfigured.class)).isEmpty();

		MockHttpServletRequestBuilder pause = put("/api/v1/orgs/{org}/monitors/{id}", org, id);
		as(owner, pause, Map.of("enabled", false)).andExpect(status().isOk());
		assertThat(events.stream(MonitorReconfigured.class))
			.containsExactly(new MonitorReconfigured(UUID.fromString(id), false));
	}

	@Test
	void update_owner_makesTheMonitorDueRightAway() throws Exception {
		String id = createdId();
		jdbc.sql("UPDATE monitors SET next_check_at = now() + interval '1 hour'").update();

		as(owner, put("/api/v1/orgs/{org}/monitors/{id}", org, id), Map.of()).andExpect(status().isOk());

		assertThat(jdbc.sql("SELECT next_check_at < now() + interval '1 minute' FROM monitors WHERE id = :id")
			.param("id", UUID.fromString(id))
			.query(Boolean.class)
			.single()).isTrue();
	}

	@Test
	void update_internalTarget_isBlockedToo() throws Exception {
		String id = createdId();

		as(owner, put("/api/v1/orgs/{org}/monitors/{id}", org, id), Map.of("target", "http://internal.example"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void delete_owner_removesIt() throws Exception {
		String id = createdId();

		as(owner, delete("/api/v1/orgs/{org}/monitors/{id}", org, id)).andExpect(status().isNoContent());

		as(owner, get("/api/v1/orgs/{org}/monitors/{id}", org, id)).andExpect(status().isNotFound());
	}

	@Test
	void admin_mayChangeMonitors() throws Exception {
		as(newMember(org, "ADMIN"), post("/api/v1/orgs/{org}/monitors", org), Map.of())
			.andExpect(status().isCreated());
	}

	@Test
	void member_mayOnlyView() throws Exception {
		String id = createdId();
		UUID member = newMember(org, "MEMBER");

		as(member, get("/api/v1/orgs/{org}/monitors", org)).andExpect(jsonPath("$", hasSize(1)));
		as(member, get("/api/v1/orgs/{org}/monitors/{id}", org, id)).andExpect(status().isOk());
		as(member, post("/api/v1/orgs/{org}/monitors", org), Map.of()).andExpect(status().isForbidden());
		as(member, put("/api/v1/orgs/{org}/monitors/{id}", org, id), Map.of()).andExpect(status().isForbidden());
		as(member, delete("/api/v1/orgs/{org}/monitors/{id}", org, id)).andExpect(status().isForbidden());
	}

	@Test
	void outsider_getsNotFoundEverywhere() throws Exception {
		String id = createdId();
		UUID outsider = newMember(newOrg(), "OWNER");

		as(outsider, get("/api/v1/orgs/{org}/monitors", org)).andExpect(status().isNotFound());
		as(outsider, get("/api/v1/orgs/{org}/monitors/{id}", org, id)).andExpect(status().isNotFound());
		as(outsider, put("/api/v1/orgs/{org}/monitors/{id}", org, id), Map.of()).andExpect(status().isNotFound());
		as(outsider, delete("/api/v1/orgs/{org}/monitors/{id}", org, id)).andExpect(status().isNotFound());
	}

	/** The subtle variant: the caller is authorized for the organization in the URL, but the monitor is not in it. */
	@Test
	void monitorOfAnotherOrg_requestedThroughOwnOrg_returns404() throws Exception {
		String id = createdId();
		UUID otherOrg = newOrg();
		UUID outsider = newMember(otherOrg, "OWNER");

		as(outsider, get("/api/v1/orgs/{org}/monitors/{id}", otherOrg, id)).andExpect(status().isNotFound());
		as(outsider, put("/api/v1/orgs/{org}/monitors/{id}", otherOrg, id), Map.of()).andExpect(status().isNotFound());
		as(outsider, delete("/api/v1/orgs/{org}/monitors/{id}", otherOrg, id)).andExpect(status().isNotFound());
		as(owner, get("/api/v1/orgs/{org}/monitors/{id}", org, id)).andExpect(status().isOk());
	}

	@Test
	void create_outsider_cannotTriggerDnsLookups() throws Exception {
		clearInvocations(resolver);

		as(newMember(newOrg(), "OWNER"), post("/api/v1/orgs/{org}/monitors", org), Map.of())
			.andExpect(status().isNotFound());

		verifyNoInteractions(resolver);
	}

	private ResultActions create(Map<String, Object> changes) throws Exception {
		return as(owner, post("/api/v1/orgs/{org}/monitors", org), changes);
	}

	private String createdId() throws Exception {
		return JsonPath.read(create(Map.of()).andReturn().getResponse().getContentAsString(), "$.id");
	}

	/** Sends a valid monitor with the given fields changed. */
	private ResultActions as(UUID userId, MockHttpServletRequestBuilder request, Map<String, Object> changes)
			throws Exception {
		Map<String, Object> body = new HashMap<>(Map.of("name", "Website", "type", "HTTP", "target",
				"https://example.com/health", "intervalSeconds", 60, "timeoutMs", 5000, "expectedStatus", 200,
				"enabled", true));
		body.putAll(changes);
		return as(userId, request.contentType(MediaType.APPLICATION_JSON)
			.content(JsonMapper.shared().writeValueAsString(body)));
	}

	private ResultActions as(UUID userId, MockHttpServletRequestBuilder request) throws Exception {
		return mvc.perform(request.with(jwt().jwt(token -> token.subject(userId.toString()))));
	}

	private UUID newOrg() {
		return jdbc.sql("INSERT INTO organizations (name, slug) VALUES ('Org', :slug) RETURNING id")
			.param("slug", UUID.randomUUID().toString())
			.query(UUID.class)
			.single();
	}

	private UUID newMember(UUID orgId, String role) {
		UUID userId = jdbc.sql("INSERT INTO users (github_id) VALUES (:githubId) RETURNING id")
			.param("githubId", GITHUB_IDS.incrementAndGet())
			.query(UUID.class)
			.single();
		jdbc.sql("INSERT INTO memberships (org_id, user_id, role) VALUES (:orgId, :userId, :role)")
			.param("orgId", orgId)
			.param("userId", userId)
			.param("role", role)
			.update();
		return userId;
	}

}
