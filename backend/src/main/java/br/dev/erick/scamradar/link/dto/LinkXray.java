package br.dev.erick.scamradar.link.dto;

import br.dev.erick.scamradar.analysis.spi.Finding;
import br.dev.erick.scamradar.link.model.LinkFacts;
import br.dev.erick.scamradar.link.model.RdapAnswer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The link x-ray (RF21-RF24): what the address really is, how old the site is and what it imitates.
 *
 * @param ageStatus FOUND, NOT_FOUND, UNKNOWN or OFF (RDAP turned off)
 * @param fromQrCode read from a QR code, so nobody could see the address (RF03)
 */
public record LinkXray(
        String url,
        String host,
        @Nullable String domain,
        @Nullable String officialBrand,
        @Nullable String imitatedBrand,
        @Nullable String imitatedDomain,
        @Nullable LocalDate registeredOn,
        @Nullable Long ageDays,
        String ageStatus,
        List<String> flags,
        boolean fromQrCode)
        implements Finding {

    public static final String KIND = "LINK";
    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    public LinkXray {
        flags = List.copyOf(flags);
    }

    public static LinkXray of(LinkFacts facts, boolean fromQrCode, @Nullable RdapAnswer age, Instant now) {
        Instant registered = age == null ? null : age.registeredAt();
        return new LinkXray(
                facts.url().text(),
                facts.url().host(),
                facts.url().registrableDomain(),
                facts.officialBrand(),
                facts.imitatedBrand(),
                facts.imitatedDomain(),
                registered == null ? null : LocalDate.ofInstant(registered, BRASILIA),
                registered == null ? null : ChronoUnit.DAYS.between(registered, now),
                age == null ? "OFF" : age.status().name(),
                facts.flags(),
                fromQrCode);
    }

    @Override
    public String kind() {
        return KIND;
    }
}
