package com.heartbeat.account.internal.auth;

import jakarta.servlet.DispatcherType;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthProperties.class)
class SecurityConfiguration {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, JwtDecoder decoder, TokenCookie tokenCookie,
			GitHubLoginSuccessHandler loginSuccessHandler, AuthProperties properties) {
		return http
			.authorizeHttpRequests(requests -> requests
				// Otherwise rendering any error page demands a login, and every 403 or 500 turns into a 401
				.dispatcherTypeMatchers(DispatcherType.ERROR)
				.permitAll()
				// Served on a separate port (see application.yaml) that must not be exposed publicly
				.requestMatchers("/actuator/health/**", "/actuator/prometheus")
				.permitAll()
				.anyRequest()
				.authenticated())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.csrf(CsrfConfigurer::spa)
			.oauth2Login(login -> login.successHandler(loginSuccessHandler)
				.failureHandler((request, response, exception) -> response
					.sendRedirect(properties.frontendUrl() + "/?error=login")))
			.addFilter(tokenFilter(decoder, tokenCookie))
			.logout(logout -> logout.logoutUrl("/api/v1/auth/logout")
				.logoutSuccessHandler((request, response, authentication) -> {
					response.addHeader(HttpHeaders.SET_COOKIE, tokenCookie.expired().toString());
					response.setStatus(HttpStatus.NO_CONTENT.value());
				}))
			.exceptionHandling(
					errors -> errors.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
			.build();
	}

	/**
	 * Registered by hand instead of through {@code oauth2ResourceServer()}, which disables CSRF protection for every
	 * request carrying a token. That is right for Authorization headers but not for cookies, which browsers attach to
	 * forged requests too.
	 */
	private BearerTokenAuthenticationFilter tokenFilter(JwtDecoder decoder, TokenCookie tokenCookie) {
		BearerTokenAuthenticationConverter converter = new BearerTokenAuthenticationConverter();
		converter.setBearerTokenResolver(tokenCookie);
		return new BearerTokenAuthenticationFilter(new ProviderManager(new JwtAuthenticationProvider(decoder)),
				converter);
	}

	@Bean
	JwtEncoder jwtEncoder(AuthProperties properties) {
		return NimbusJwtEncoder.withSecretKey(properties.signingKey()).build();
	}

	@Bean
	JwtDecoder jwtDecoder(AuthProperties properties) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(properties.signingKey())
			.macAlgorithm(MacAlgorithm.HS256)
			.build();
		decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(TokenService.ISSUER));
		return decoder;
	}

}
