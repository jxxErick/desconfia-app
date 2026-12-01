package br.dev.erick.scamradar.brand.service;

import br.dev.erick.scamradar.brand.BrandInfo;
import br.dev.erick.scamradar.brand.BrandMention;
import br.dev.erick.scamradar.brand.Brands;
import br.dev.erick.scamradar.brand.model.Brand;
import br.dev.erick.scamradar.brand.model.BrandDefinition;
import br.dev.erick.scamradar.brand.repository.BrandRepository;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The brand catalog backed by the database, kept in memory for the detectors (they run many times a second). */
@Service
public class BrandService implements Brands {

    private static final Logger log = LoggerFactory.getLogger(BrandService.class);

    private final BrandRepository repository;
    private final Clock clock;
    private volatile BrandMatcher matcher = BrandMatcher.of(CatalogBrands.definitions());

    public BrandService(BrandRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Adds catalog brands missing from the table (guardian edits survive) and reloads. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedAndReload() {
        Set<String> existing = repository.findAll().stream().map(Brand::name).collect(Collectors.toSet());
        List<Brand> missing = CatalogBrands.definitions().stream()
                .filter(definition -> !existing.contains(definition.info().name()))
                .map(definition -> new Brand(definition, clock.instant()))
                .toList();
        repository.saveAll(missing);
        if (!missing.isEmpty()) {
            log.info("Brand catalog: {} brands added", missing.size());
        }
        reload();
    }

    @Transactional(readOnly = true)
    public void reload() {
        List<BrandDefinition> active = repository.findAll().stream()
                .filter(Brand::isActive)
                .map(Brand::toDefinition)
                .toList();
        matcher = BrandMatcher.of(active);
    }

    @Override
    public List<BrandInfo> all() {
        return matcher.brands();
    }

    @Override
    public List<BrandMention> mentionsIn(String text) {
        return matcher.mentionsIn(text);
    }

    @Override
    public Optional<BrandInfo> byBankCode(String code) {
        return matcher.byBankCode(code);
    }
}
