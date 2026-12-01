package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.dto.AnalysisResponse;
import br.dev.erick.scamradar.analysis.dto.AnalysisResponses;
import br.dev.erick.scamradar.analysis.dto.AnalysisSummary;
import br.dev.erick.scamradar.analysis.dto.HistoryPage;
import br.dev.erick.scamradar.analysis.model.Analysis;
import br.dev.erick.scamradar.analysis.model.AnalysisStatus;
import br.dev.erick.scamradar.analysis.repository.AnalysisRepository;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads for the screens. Authorization lives here, not only on the routes: a protected member sees only their own
 * analyses, the guardian sees the family's (docs/02-design.md §15).
 */
@Component
@Transactional(readOnly = true)
public class AnalysisReader {

    private static final int MAX_PAGE = 50;

    private final AnalysisRepository repository;
    private final JsonMapper json;

    public AnalysisReader(AnalysisRepository repository, JsonMapper json) {
        this.repository = repository;
        this.json = json;
    }

    public Optional<AnalysisResponse> response(UUID id) {
        return repository.findById(id).map(analysis -> AnalysisResponses.of(analysis, json));
    }

    public AnalysisResponse responseFor(CurrentUser user, UUID id) {
        return AnalysisResponses.of(visible(user, id), json);
    }

    public void requireVisible(CurrentUser user, UUID id) {
        visible(user, id);
    }

    public boolean isFinished(UUID id) {
        return repository
                .findById(id)
                .map(analysis -> analysis.status() != AnalysisStatus.RUNNING)
                .orElse(true);
    }

    public HistoryPage history(CurrentUser user, @Nullable Instant before, int size) {
        int limit = Math.clamp(size, 1, MAX_PAGE);
        Instant cursor = before == null ? Instant.now().plusSeconds(60) : before;
        List<Analysis> page = user.guardian()
                ? repository.history(cursor, Limit.of(limit))
                : repository.historyOf(user.id(), cursor, Limit.of(limit));
        List<AnalysisSummary> items =
                page.stream().map(AnalysisResponses::summary).toList();
        Instant next = page.size() == limit ? page.getLast().createdAt() : null;
        return new HistoryPage(items, next);
    }

    private Analysis visible(CurrentUser user, UUID id) {
        return repository
                .findById(id)
                .filter(analysis -> user.guardian() || analysis.belongsTo(user.id()))
                .orElseThrow(() -> NotFoundException.of("Análise"));
    }
}
