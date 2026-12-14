package com.heartbeat.shared.net;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PublicHostGuardTest {

	@ParameterizedTest
	@ValueSource(strings = { "0.0.0.0", "10.0.0.1", "100.64.0.1", "127.0.0.1", "127.255.255.255", "169.254.169.254",
			"172.16.0.1", "172.31.255.255", "192.168.1.1", "198.18.0.1", "224.0.0.1", "255.255.255.255", "::", "::1",
			"::ffff:127.0.0.1", "::ffff:169.254.169.254", "::127.0.0.1", "64:ff9b::7f00:1", "fc00::1", "fd00:ec2::254",
			"fe80::1", "ff02::1", "2001::1", "2001:db8::1", "2002:7f00:1::", "3fff::1" })
	void isPublic_internalOrSpecialAddress_isFalse(String literal) {
		assertThat(PublicHostGuard.isPublic(InetAddress.ofLiteral(literal))).isFalse();
	}

	@ParameterizedTest
	@ValueSource(strings = { "1.1.1.1", "9.255.255.255", "11.0.0.0", "100.128.0.0", "172.15.255.255", "172.32.0.0",
			"169.253.255.255", "192.167.255.255", "223.255.255.255", "2606:4700:4700::1111", "2001:4860:4860::8888",
			"::ffff:1.1.1.1" })
	void isPublic_publicAddress_isTrue(String literal) {
		assertThat(PublicHostGuard.isPublic(InetAddress.ofLiteral(literal))).isTrue();
	}

	/** Uses the real resolver: these never reach DNS, and text-based filters famously miss them. */
	@ParameterizedTest
	@ValueSource(strings = { "localhost", "127.1", "2130706433", "0x7f000001", "[::1]",
			"[::ffff:7f00:1]" })
	void resolvePublic_disguisedLoopback_isBlocked(String host) {
		PublicHostGuard guard = new PublicHostGuard(InetAddress::getAllByName);

		assertThatExceptionOfType(BlockedHostException.class).isThrownBy(() -> guard.resolvePublic(host));
	}

	/**
	 * C-based clients read a leading zero as octal and would connect to 127.0.0.1. Java reads decimal, which is why
	 * callers must connect to the returned address instead of passing the name on.
	 */
	@Test
	void resolvePublic_leadingZero_returnsTheDecimalReading() throws Exception {
		PublicHostGuard guard = new PublicHostGuard(InetAddress::getAllByName);

		assertThat(guard.resolvePublic("0177.0.0.1")).containsExactly(InetAddress.ofLiteral("177.0.0.1"));
	}

	@Test
	void resolvePublic_oneOfSeveralAddressesIsPrivate_isBlocked() {
		PublicHostGuard guard = guardResolvingTo("1.1.1.1", "10.0.0.1");

		assertThatExceptionOfType(BlockedHostException.class).isThrownBy(() -> guard.resolvePublic("mixed.example"));
	}

	@Test
	void resolvePublic_publicHost_returnsTheAddressesToConnectTo() throws Exception {
		assertThat(guardResolvingTo("1.1.1.1").resolvePublic("ok.example"))
			.containsExactly(InetAddress.ofLiteral("1.1.1.1"));
	}

	@Test
	void resolvePublic_unknownHost_isBlocked() {
		PublicHostGuard guard = new PublicHostGuard(host -> {
			throw new UnknownHostException(host);
		});

		assertThatExceptionOfType(BlockedHostException.class).isThrownBy(() -> guard.resolvePublic("nope.example"))
			.withMessage("host could not be found");
	}

	private static PublicHostGuard guardResolvingTo(String... addresses) {
		InetAddress[] resolved = Arrays.stream(addresses)
			.map(InetAddress::ofLiteral)
			.toArray(InetAddress[]::new);
		return new PublicHostGuard(host -> resolved);
	}

}
