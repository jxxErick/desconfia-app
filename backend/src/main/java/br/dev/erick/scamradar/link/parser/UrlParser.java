package br.dev.erick.scamradar.link.parser;

import br.dev.erick.scamradar.link.model.ParsedUrl;
import com.google.common.net.InetAddresses;
import com.google.common.net.InternetDomainName;
import java.net.IDN;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Turns a link as written ("Itau-Seguranca.com/login", "http://1.2.3.4/x") into a {@link ParsedUrl} (RF21). */
public final class UrlParser {

    private static final Pattern PARTS =
            Pattern.compile("^(?:([a-z][a-z0-9+.-]*)://)?([^/?#]*)(.*)$", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern LABEL_SEPARATORS = Pattern.compile("[.-]");

    private UrlParser() {}

    public static Optional<ParsedUrl> parse(String written) {
        String text = written.strip();
        Matcher parts = PARTS.matcher(text);
        if (!parts.matches()) {
            return Optional.empty();
        }
        @Nullable String scheme = parts.group(1);
        try {
            String authority = asciiAuthority(parts.group(2));
            URI uri = new URI((scheme == null ? "http" : scheme) + "://" + authority + parts.group(3));
            String rawHost = uri.getHost();
            if (rawHost == null || rawHost.isBlank()) {
                return Optional.empty();
            }
            return build(text, scheme == null ? null : scheme.toLowerCase(Locale.ROOT), rawHost);
        } catch (URISyntaxException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    // the URI class only takes ASCII host names: itaú.com becomes xn--ita-yla.com, user info and port stay as written
    private static String asciiAuthority(String authority) {
        int at = authority.lastIndexOf('@');
        String userInfo = authority.substring(0, at + 1);
        String hostAndPort = authority.substring(at + 1);
        if (hostAndPort.startsWith("[")) {
            return authority;
        }
        int colon = hostAndPort.indexOf(':');
        String host = colon < 0 ? hostAndPort : hostAndPort.substring(0, colon);
        String port = colon < 0 ? "" : hostAndPort.substring(colon);
        return userInfo + IDN.toASCII(host, IDN.ALLOW_UNASSIGNED) + port;
    }

    private static Optional<ParsedUrl> build(String text, @Nullable String scheme, String rawHost) {
        String host = stripBrackets(rawHost).toLowerCase(Locale.ROOT);
        if (InetAddresses.isInetAddress(host)) {
            return Optional.of(new ParsedUrl(text, scheme, host, null, host, true, List.of()));
        }
        if (host.indexOf('.') < 0) {
            // "mailto:", "localhost": a name without a dot is not a site anyone can visit
            return Optional.empty();
        }
        String registrable = registrable(host);
        String site = siteOf(host, registrable);
        List<String> labels = Arrays.stream(LABEL_SEPARATORS.split(withoutSuffix(host)))
                .filter(label -> !label.isBlank())
                .toList();
        return Optional.of(new ParsedUrl(text, scheme, host, registrable, site, false, labels));
    }

    private static @Nullable String registrable(String host) {
        try {
            InternetDomainName name = InternetDomainName.from(host);
            return name.isUnderRegistrySuffix()
                    ? name.topDomainUnderRegistrySuffix().toString()
                    : null;
        } catch (IllegalArgumentException | IllegalStateException e) {
            return null;
        }
    }

    // fulano.vercel.app: the registry suffix is "app", but "vercel.app" is a private suffix, so the site is fulano's
    private static String siteOf(String host, @Nullable String registrable) {
        try {
            InternetDomainName name = InternetDomainName.from(host);
            if (name.isUnderPublicSuffix()) {
                return name.topPrivateDomain().toString();
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            // not a domain the list knows: fall back below
        }
        return registrable != null ? registrable : host;
    }

    private static String withoutSuffix(String domain) {
        try {
            InternetDomainName name = InternetDomainName.from(domain);
            InternetDomainName publicSuffix = name.publicSuffix();
            if (publicSuffix != null) {
                String suffix = publicSuffix.toString();
                return domain.length() > suffix.length()
                        ? domain.substring(0, domain.length() - suffix.length() - 1)
                        : domain;
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            // keep it whole
        }
        return domain;
    }

    private static String stripBrackets(String host) {
        return host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
    }
}
