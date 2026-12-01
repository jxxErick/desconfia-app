package br.dev.erick.scamradar.shared.http;

import java.net.InetAddress;
import java.net.UnknownHostException;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.SystemDefaultDnsResolver;

/**
 * Resolves and checks the answer in the same step the connection uses, so a DNS answer that changes between a check
 * and the connect (DNS rebinding) cannot sneak a private address in.
 */
public final class GuardedDnsResolver implements DnsResolver {

    private final AddressPolicy policy;

    public GuardedDnsResolver(AddressPolicy policy) {
        this.policy = policy;
    }

    @Override
    public InetAddress[] resolve(String host) throws UnknownHostException {
        InetAddress[] addresses = SystemDefaultDnsResolver.INSTANCE.resolve(host);
        for (InetAddress address : addresses) {
            if (!policy.allows(address)) {
                throw new BlockedAddressException(host);
            }
        }
        return addresses;
    }

    @Override
    public String resolveCanonicalHostname(String host) throws UnknownHostException {
        return SystemDefaultDnsResolver.INSTANCE.resolveCanonicalHostname(host);
    }

    /** The host resolves to an address the policy forbids. */
    public static final class BlockedAddressException extends UnknownHostException {

        private static final long serialVersionUID = 1L;

        BlockedAddressException(String host) {
            super("blocked address for " + host);
        }
    }
}
