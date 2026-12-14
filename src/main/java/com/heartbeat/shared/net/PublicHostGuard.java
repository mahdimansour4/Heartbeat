package com.heartbeat.shared.net;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Component;

/**
 * Prevents server-side request forgery: users choose which hosts we contact, so without this they could reach our own
 * network or the cloud metadata service through us.
 * <p>
 * Checking when a target is saved only gives early feedback. A name can resolve to a public address now and a private
 * one later (DNS rebinding), so code that connects must call this again and connect to the addresses it returns, rather
 * than resolve the name a second time.
 */
@Component
public class PublicHostGuard {

	/** Special-purpose ranges from the IANA IPv4 registry. */
	private static final List<CidrBlock> BLOCKED_IPV4 = blocks("0.0.0.0/8", "10.0.0.0/8", "100.64.0.0/10",
			"127.0.0.0/8", "169.254.0.0/16", "172.16.0.0/12", "192.0.0.0/24", "192.0.2.0/24", "192.88.99.0/24",
			"192.168.0.0/16", "198.18.0.0/15", "198.51.100.0/24", "203.0.113.0/24", "224.0.0.0/4", "240.0.0.0/4");

	/** IPv6 is mostly unassigned, so allow the one public range instead of listing everything that is not. */
	private static final CidrBlock GLOBAL_IPV6 = CidrBlock.parse("2000::/3");

	/** Exceptions inside the public range. Teredo (in 2001::/23) and 6to4 (2002::/16) can embed private IPv4. */
	private static final List<CidrBlock> BLOCKED_IPV6 = blocks("2001::/23", "2001:db8::/32", "2002::/16", "3fff::/20");

	private final HostResolver resolver;

	PublicHostGuard(HostResolver resolver) {
		this.resolver = resolver;
	}

	/**
	 * Judges the resolved addresses, never the text, because {@code 127.0.0.1} has many spellings. One non-public
	 * address is enough to refuse, since a client may connect to any of them.
	 */
	public List<InetAddress> resolvePublic(String host) throws BlockedHostException {
		List<InetAddress> addresses = resolve(host);
		if (addresses.isEmpty() || !addresses.stream().allMatch(PublicHostGuard::isPublic)) {
			throw new BlockedHostException("must point to a public address");
		}
		return addresses;
	}

	private List<InetAddress> resolve(String host) throws BlockedHostException {
		try {
			return List.of(resolver.resolve(host));
		}
		catch (UnknownHostException exception) {
			throw new BlockedHostException("host could not be found");
		}
	}

	static boolean isPublic(InetAddress address) {
		if (address instanceof Inet4Address) {
			return BLOCKED_IPV4.stream().noneMatch(block -> block.contains(address));
		}
		return GLOBAL_IPV6.contains(address) && BLOCKED_IPV6.stream().noneMatch(block -> block.contains(address));
	}

	private static List<CidrBlock> blocks(String... cidrs) {
		return Arrays.stream(cidrs).map(CidrBlock::parse).toList();
	}

}
