package com.heartbeat.account.internal.auth;

import java.io.IOException;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import com.heartbeat.account.internal.user.UserService;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/** Swaps the GitHub identity for our own token and sends the browser back to the frontend. */
@Component
class GitHubLoginSuccessHandler implements AuthenticationSuccessHandler {

	private final UserService users;

	private final TokenService tokens;

	private final TokenCookie cookie;

	private final AuthProperties properties;

	GitHubLoginSuccessHandler(UserService users, TokenService tokens, TokenCookie cookie, AuthProperties properties) {
		this.users = users;
		this.tokens = tokens;
		this.cookie = cookie;
		this.properties = properties;
	}

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
			Authentication authentication) throws IOException {
		OAuth2User gitHubUser = (OAuth2User) authentication.getPrincipal();
		Number gitHubId = gitHubUser.getAttribute("id");
		UUID userId = users.provisionFromGitHub(gitHubId.longValue(), gitHubUser.getAttribute("email"));

		endLoginSession(request);
		response.addHeader(HttpHeaders.SET_COOKIE, cookie.holding(tokens.issueFor(userId)).toString());
		response.sendRedirect(properties.frontendUrl().toString());
	}

	/** The session only held the OAuth2 state between the two redirects; the token replaces it. */
	private void endLoginSession(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
	}

}
