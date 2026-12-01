package br.dev.erick.scamradar.brand;

import br.dev.erick.scamradar.shared.text.TextNormalizer;
import java.util.List;
import java.util.Locale;

/**
 * An official brand or agency as other modules see it.
 *
 * @param aliases folded names (lowercase, no accents)
 * @param officialDomains registrable domains (or suffixes like gov.br) that belong to the brand
 * @param bankCodes COMPE codes, for banks
 */
public record BrandInfo(
        String name,
        BrandCategory category,
        List<String> aliases,
        List<String> officialDomains,
        List<String> officialPhones,
        List<String> bankCodes) {

    public BrandInfo {
        aliases = List.copyOf(aliases);
        officialDomains = List.copyOf(officialDomains);
        officialPhones = List.copyOf(officialPhones);
        bankCodes = List.copyOf(bankCodes);
    }

    /** True for the official domain itself and any of its subdomains. */
    public boolean ownsHost(String host) {
        String lower = host.toLowerCase(Locale.ROOT);
        return officialDomains.stream().anyMatch(domain -> lower.equals(domain) || lower.endsWith("." + domain));
    }

    public boolean usesBankCode(String code) {
        return bankCodes.contains(code);
    }

    /** Whether a free text (a Pix receiver, a bank name) names this brand. */
    public boolean isNamedIn(String text) {
        String folded = TextNormalizer.normalize(text);
        return folded.contains(TextNormalizer.normalize(name))
                || aliases.stream().anyMatch(folded::contains);
    }
}
