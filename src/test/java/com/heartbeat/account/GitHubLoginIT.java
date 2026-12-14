package com.heartbeat.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.Cookie;

import com.heartbeat.TestcontainersConfiguration;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.util.UriComponentsBuilder;

/** Walks through the whole OAuth2 redirect dance against a stand-in for GitHub. */
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class GitHubLoginIT {

	private static final HttpServer GITHUB = startFakeGitHub();

	private final MockMvc mvc;

	@Autowired
	GitHubLoginIT(MockMvc mvc) {
		this.mvc = mvc;
	}

	@DynamicPropertySource
	static void pointAtFakeGitHub(DynamicPropertyRegistry registry) {
		String base = "http://localhost:" + GITHUB.getAddress().getPort();
		registry.add("spring.security.oauth2.client.provider.github.token-uri", () -> base + "/token");
		registry.add("spring.security.oauth2.client.provider.github.user-info-uri", () -> base + "/user");
	}

	@AfterAll
	static void stopFakeGitHub() {
		GITHUB.stop(0);
	}

	@Test
	void login_gitHubApproves_setsACookieThatAuthenticatesTheApi() throws Exception {
		MvcResult start = mvc.perform(get("/oauth2/authorization/github")).andReturn();

		MvcResult callback = mvc
			.perform(get("/login/oauth2/code/github").session((MockHttpSession) start.getRequest().getSession())
				.param("code", "a-code")
				.param("state", stateFrom(start)))
			.andExpect(redirectedUrl("http://frontend.test"))
			.andExpect(cookie().httpOnly("heartbeat_token", true))
			.andExpect(cookie().sameSite("heartbeat_token", "Lax"))
			.andReturn();

		Cookie token = callback.getResponse().getCookie("heartbeat_token");
		mvc.perform(get("/api/v1/me").cookie(token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.email").value("octocat@example.com"));
	}

	@Test
	void login_forgedState_isRejectedWithoutACookie() throws Exception {
		MvcResult callback = mvc
			.perform(get("/login/oauth2/code/github").param("code", "a-code").param("state", "forged"))
			.andExpect(redirectedUrl("http://frontend.test/?error=login"))
			.andReturn();

		assertThat(callback.getResponse().getCookie("heartbeat_token")).isNull();
	}

	private static String stateFrom(MvcResult start) {
		String state = UriComponentsBuilder.fromUriString(start.getResponse().getRedirectedUrl())
			.build()
			.getQueryParams()
			.getFirst("state");
		return URLDecoder.decode(state, StandardCharsets.UTF_8);
	}

	private static HttpServer startFakeGitHub() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
			respondWith(server, "/token", """
					{"access_token": "gh-token", "token_type": "bearer", "scope": "read:user"}""");
			respondWith(server, "/user", """
					{"id": 583231, "login": "octocat", "email": "octocat@example.com"}""");
			server.start();
			return server;
		}
		catch (IOException exception) {
			throw new IllegalStateException(exception);
		}
	}

	private static void respondWith(HttpServer server, String path, String json) {
		byte[] body = json.getBytes(StandardCharsets.UTF_8);
		server.createContext(path, exchange -> {
			exchange.getRequestBody().readAllBytes();
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, body.length);
			try (var response = exchange.getResponseBody()) {
				response.write(body);
			}
		});
	}

}
