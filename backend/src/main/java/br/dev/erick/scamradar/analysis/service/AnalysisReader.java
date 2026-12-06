package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.AnalysisCase;
import br.dev.erick.scamradar.analysis.AnalysisFigures;
import br.dev.erick.scamradar.analysis.AnalysisFigures.BrandCount;
import br.dev.erick.scamradar.analysis.AnalysisFigures.MonthVerdict;
import br.dev.erick.scamradar.analysis.AnalysisFigures.TypeCount;
import br.dev.erick.scamradar.analysis.AnalysisOverview;
import br.dev.erick.scamradar.analysis.AnalysisQueries;
import br.dev.erick.scamradar.analysis.dto.AnalysisResponse;
import br.dev.erick.scamradar.analysis.dto.AnalysisResponses;
import br.dev.erick.scamradar.analysis.dto.AnalysisSummary;
import br.dev.erick.scamradar.analysis.dto.HistoryPage;
import br.dev.erick.scamradar.analysis.model.Analysis;
import br.dev.erick.scamradar.analysis.model.AnalysisStatus;
import br.dev.erick.scamradar.analysis.model.FileType;
import br.dev.erick.scamradar.analysis.model.StoredFile;
import br.dev.erick.scamradar.analysis.repository.AnalysisRepository;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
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
public class AnalysisReader implements AnalysisQueries {

    private static final int MAX_PAGE = 50;
    private static final int EXCERPT_LENGTH = 140;
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    /** The signals whose subject is a brand: the message speaks for it, or a link imitates it. */
    private static final List<String> BRAND_CODES = List.of("MSG_BRAND_MENTION", "LINK_LOOKALIKE");

    private final AnalysisRepository repository;
    private final JsonMapper json;
    private final Clock clock;

    public AnalysisReader(AnalysisRepository repository, JsonMapper json, Clock clock) {
        this.repository = repository;
        this.json = json;
        this.clock = clock;
    }

    @Override
    public AnalysisFigures figuresSince(Instant from, int topBrands) {
        List<MonthVerdict> verdicts = repository
                .verdictsByMonth(from, clock.getZone().getId())
                .stream()
                .flatMap(row -> known(Verdict.class, row.getVerdict()).stream()
                        .map(verdict -> new MonthVerdict(YearMonth.parse(row.getMonth()), verdict, row.getTotal())))
                .toList();
        List<TypeCount> scamTypes = repository.flaggedByScamType(from).stream()
                .flatMap(row ->
                        known(ScamType.class, row.getType()).stream().map(type -> new TypeCount(type, row.getTotal())))
                .toList();
        List<BrandCount> brands = repository.flaggedSubjects(from, BRAND_CODES, topBrands).stream()
                .map(row -> new BrandCount(row.getSubject(), row.getTotal()))
                .toList();
        return new AnalysisFigures(verdicts, scamTypes, brands);
    }

    /** A value stored before a rename is left out of the figures, not a failure. */
    private static <E extends Enum<E>> Optional<E> known(Class<E> type, String name) {
        try {
            return Optional.of(Enum.valueOf(type, name));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<AnalysisOverview> overview(UUID id) {
        return repository.findById(id).map(AnalysisReader::overviewOf);
    }

    @Override
    public Optional<AnalysisCase> caseOf(UUID id) {
        return repository
                .findById(id)
                .map(analysis -> new AnalysisCase(
                        analysis.id(),
                        analysis.userId(),
                        analysis.verdict(),
                        analysis.scamType(),
                        analysis.contentText(),
                        analysis.summary()));
    }

    @Override
    public Optional<AnalysisOverview> visibleTo(CurrentUser user, UUID id) {
        return repository
                .findById(id)
                .filter(analysis -> user.guardian() || analysis.belongsTo(user.id()))
                .map(AnalysisReader::overviewOf);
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

    /** A file of an analysis the person can see; anyone else gets "not found", not "forbidden". */
    public StoredFile visibleFile(CurrentUser user, UUID id, long fileId) {
        return visible(user, id).files().stream()
                .filter(file -> file.id() == fileId)
                .findFirst()
                .map(file -> new StoredFile(
                        file.name(),
                        FileType.ofMediaType(file.mediaType()).orElseThrow(),
                        file.size(),
                        file.sha256(),
                        file.path()))
                .orElseThrow(() -> NotFoundException.of("o arquivo"));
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
                .orElseThrow(() -> NotFoundException.of("a análise"));
    }

    private static AnalysisOverview overviewOf(Analysis analysis) {
        return new AnalysisOverview(
                analysis.id(),
                analysis.userId(),
                analysis.verdict(),
                analysis.score(),
                analysis.scamType(),
                excerpt(analysis.contentText()),
                analysis.createdAt());
    }

    /** The start of the message, cut at a space: enough to recognize it in a list. */
    static @Nullable String excerpt(@Nullable String text) {
        if (text == null) {
            return null;
        }
        String flat = WHITESPACE.matcher(text.strip()).replaceAll(" ");
        if (flat.length() <= EXCERPT_LENGTH) {
            return flat;
        }
        int cut = flat.lastIndexOf(' ', EXCERPT_LENGTH);
        return flat.substring(0, cut > EXCERPT_LENGTH / 2 ? cut : EXCERPT_LENGTH) + "…";
    }
}
