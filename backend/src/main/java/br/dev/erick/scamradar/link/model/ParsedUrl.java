package br.dev.erick.scamradar.link.model;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A link found in the message, normalized.
 *
 * @param text the link as written
 * @param scheme http or https; empty when written without one
 * @param host lowercase, in ASCII (punycode kept as xn--)
 * @param registrableDomain the domain under the public suffix (itau.com.br), the one asked to RDAP; empty for IPs
 * @param site the domain that identifies the site: the registrable domain, or the private one on shared hosting
 *     (fulano.vercel.app)
 * @param labels the parts of the host name without the public suffix, split by dots and hyphens
 *     (nubank.conta-segura.app -> nubank, conta, segura)
 */
public record ParsedUrl(
        String text,
        @Nullable String scheme,
        String host,
        @Nullable String registrableDomain,
        String site,
        boolean ipAddress,
        List<String> labels) {

    public ParsedUrl {
        labels = List.copyOf(labels);
    }

    public boolean isPunycode() {
        return host.contains("xn--");
    }

    public boolean isPlainHttp() {
        return "http".equals(scheme);
    }

    /** The last label of the host (com, br, xyz). */
    public String topLevelDomain() {
        int dot = host.lastIndexOf('.');
        return dot < 0 ? host : host.substring(dot + 1);
    }

    /** The host is the domain or a subdomain of it. */
    public boolean hostIsUnder(String domain) {
        return host.equals(domain) || host.endsWith("." + domain);
    }
}
