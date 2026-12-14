package com.heartbeat.checker.internal;

import java.net.InetAddress;
import java.net.UnknownHostException;

import com.heartbeat.shared.net.BlockedHostException;
import com.heartbeat.shared.net.PublicHostGuard;

import org.apache.hc.client5.http.DnsResolver;
import org.springframework.stereotype.Component;

/**
 * Closes the DNS rebinding hole: the HTTP client connects to exactly the addresses returned here, so a name that was
 * public when its monitor was saved cannot lead to our own network now.
 */
@Component
class GuardedDnsResolver implements DnsResolver {

	private final PublicHostGuard guard;

	GuardedDnsResolver(PublicHostGuard guard) {
		this.guard = guard;
	}

	@Override
	public InetAddress[] resolve(String host) throws UnknownHostException {
		try {
			return guard.resolvePublic(host).toArray(InetAddress[]::new);
		}
		catch (BlockedHostException exception) {
			throw new UnknownHostException("Host " + exception.getMessage());
		}
	}

	@Override
	public String resolveCanonicalHostname(String host) {
		return host;
	}

}
