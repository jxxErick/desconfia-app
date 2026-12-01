package br.dev.erick.scamradar.brand.model;

import br.dev.erick.scamradar.brand.BrandCategory;
import br.dev.erick.scamradar.brand.BrandInfo;
import br.dev.erick.scamradar.shared.text.TextNormalizer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

/** A row of the brand catalog (RF42); seeded from brand/brands.yml and editable by the guardian. */
@Entity
@Table(name = "brand")
public class Brand {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BrandCategory category;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private List<String> aliases = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private List<String> patterns = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "official_domains", nullable = false, columnDefinition = "text[]")
    private List<String> officialDomains = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "official_phones", nullable = false, columnDefinition = "text[]")
    private List<String> officialPhones = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "bank_codes", nullable = false, columnDefinition = "text[]")
    private List<String> bankCodes = new ArrayList<>();

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Brand() {}

    public Brand(BrandDefinition definition, Instant now) {
        BrandInfo info = definition.info();
        this.name = info.name();
        this.category = info.category();
        this.aliases = new ArrayList<>(info.aliases());
        this.patterns = new ArrayList<>(definition.patterns());
        this.officialDomains = new ArrayList<>(info.officialDomains());
        this.officialPhones = new ArrayList<>(info.officialPhones());
        this.bankCodes = new ArrayList<>(info.bankCodes());
        this.updatedAt = now;
    }

    public String name() {
        return name;
    }

    public boolean isActive() {
        return active;
    }

    public BrandDefinition toDefinition() {
        var info = new BrandInfo(
                name,
                category,
                aliases.stream().map(TextNormalizer::normalize).toList(),
                officialDomains,
                officialPhones,
                bankCodes);
        return new BrandDefinition(info, patterns);
    }
}
