package com.heartbeat.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import jakarta.servlet.http.Cookie;

import com.heartbeat.TestcontainersConfiguration;
import com.heartbeat.account.internal.auth.TokenService;
import com.heartbeat.account.internal.user.UserService;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.util.ObjectUtils;

@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AccountApiIT {

	private static final AtomicLong GITHUB_IDS = new AtomicLong(1);

	private final MockMvc mvc;

	private final UserService users;

	private final TokenService tokens;

	@Autowired
	AccountApiIT(MockMvc mvc, UserService users, TokenService tokens) {
		this.mvc = mvc;
		this.users = users;
		this.tokens = tokens;
	}

	@Test
	void me_withoutToken_returns401() throws Exception {
		mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
	}

	@Test
	void me_invalidToken_returns401() throws Exception {
		mvc.perform(get("/api/v1/me").cookie(new Cookie("heartbeat_token", "not.a.token")))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void me_validToken_returnsTheUser() throws Exception {
		UUID userId = newUser();

		mvc.perform(get("/api/v1/me").cookie(loginAs(userId)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(userId.toString()))
			.andExpect(jsonPath("$.email").value("user@example.com"));
	}

	@Test
	void provisionFromGitHub_returningUser_keepsTheSameId() {
		long githubId = GITHUB_IDS.incrementAndGet();
		UUID first = users.provisionFromGitHub(githubId, "old@example.com");
		UUID second = users.provisionFromGitHub(githubId, null);

		assertThat(second).isEqualTo(first);
		assertThat(users.get(second).getEmail()).isEmpty();
	}

	@Test
	void createOrg_validRequest_makesTheCallerOwner() throws Exception {
		UUID userId = newUser();

		createOrg(userId, "Acme", "acme").andExpect(status().isCreated())
			.andExpect(jsonPath("$.role").value("OWNER"))
			.andExpect(jsonPath("$.plan").value("FREE"));

		mvc.perform(get("/api/v1/orgs").cookie(loginAs(userId)))
			.andExpect(jsonPath("$", hasSize(1)))
			.andExpect(jsonPath("$[0].slug").value("acme"));
	}

	@Test
	void createOrg_slugTaken_returns409() throws Exception {
		createOrg(newUser(), "First", "taken").andExpect(status().isCreated());

		createOrg(newUser(), "Second", "taken").andExpect(status().isConflict())
			.andExpect(jsonPath("$.detail").value("Slug 'taken' is already taken"));
	}

	@Test
	void createOrg_invalidInput_returns400WithFieldErrors() throws Exception {
		createOrg(newUser(), " ", "Not A Slug").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.name").exists())
			.andExpect(jsonPath("$.errors.slug").exists());
	}

	@Test
	void createOrg_withoutCsrfToken_returns403() throws Exception {
		mvc.perform(createOrgRequest(newUser(), "Forged", "forged")).andExpect(status().isForbidden());
	}

	@Test
	void getOrg_member_returnsIt() throws Exception {
		UUID userId = newUser();
		String orgId = idOf(createOrg(userId, "Mine", "mine"));

		mvc.perform(get("/api/v1/orgs/{id}", orgId).cookie(loginAs(userId)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("Mine"));
	}

	@Test
	void getOrg_otherTenant_returns404AndIsNotListed() throws Exception {
		String orgId = idOf(createOrg(newUser(), "Private", "private"));
		Cookie outsider = loginAs(newUser());

		mvc.perform(get("/api/v1/orgs/{id}", orgId).cookie(outsider)).andExpect(status().isNotFound());
		mvc.perform(get("/api/v1/orgs").cookie(outsider)).andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void logout_loggedIn_clearsTheCookie() throws Exception {
		mvc.perform(post("/api/v1/auth/logout").cookie(loginAs(newUser())).with(csrfAsSentByTheBrowser()))
			.andExpect(status().isNoContent())
			.andExpect(cookie().maxAge("heartbeat_token", 0));
	}

	private UUID newUser() {
		return users.provisionFromGitHub(GITHUB_IDS.incrementAndGet(), "user@example.com");
	}

	private Cookie loginAs(UUID userId) {
		return new Cookie("heartbeat_token", tokens.issueFor(userId));
	}

	private ResultActions createOrg(UUID userId, String name, String slug) throws Exception {
		return mvc.perform(createOrgRequest(userId, name, slug).with(csrfAsSentByTheBrowser()));
	}

	private MockHttpServletRequestBuilder createOrgRequest(UUID userId, String name, String slug) {
		return post("/api/v1/orgs").cookie(loginAs(userId))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"name": "%s", "slug": "%s"}
					""".formatted(name, slug));
	}

	/** The SPA reads the XSRF-TOKEN cookie and echoes it in a header, which a forging site cannot do. */
	private static RequestPostProcessor csrfAsSentByTheBrowser() {
		return request -> {
			String token = UUID.randomUUID().toString();
			request.setCookies(ObjectUtils.addObjectToArray(request.getCookies(), new Cookie("XSRF-TOKEN", token)));
			request.addHeader("X-XSRF-TOKEN", token);
			return request;
		};
	}

	private static String idOf(ResultActions result) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
	}

}
