package br.dev.erick.scamradar.brand;

import br.dev.erick.scamradar.brand.service.CatalogBrands;
import java.util.List;
import java.util.Optional;

/** The catalog of official brands (public API of the brand module). */
public interface Brands {

    List<BrandInfo> all();

    /** Brands named in the text, in text order, once each. */
    List<BrandMention> mentionsIn(String text);

    Optional<BrandInfo> byBankCode(String code);

    /** The versioned catalog in memory, without the database (tests and tools). */
    static Brands catalog() {
        return CatalogBrands.load();
    }
}
