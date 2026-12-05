package br.dev.erick.scamradar.education.service;

import br.dev.erick.scamradar.analysis.ScamTypes;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.education.dto.ScamTypeResponse;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * The scam library (RF37), read from the catalog the analysis uses for its advice, so the result and the library
 * never disagree. GENERIC is the safety net of the analysis, not a scam to learn about.
 */
@Service
public class LibraryService {

    public List<ScamTypeResponse> scamTypes() {
        return ScamTypes.all().stream()
                .filter(info -> info.type() != ScamType.GENERIC)
                .map(ScamTypeResponse::of)
                .toList();
    }
}
