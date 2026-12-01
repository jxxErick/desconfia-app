package br.dev.erick.scamradar.brand.model;

import br.dev.erick.scamradar.brand.BrandInfo;
import java.util.List;

/** A brand plus the extra regular expressions used to spot it in a text. */
public record BrandDefinition(BrandInfo info, List<String> patterns) {

    public BrandDefinition {
        patterns = List.copyOf(patterns);
    }
}
