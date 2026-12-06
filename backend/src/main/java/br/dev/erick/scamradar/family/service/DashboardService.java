package br.dev.erick.scamradar.family.service;

import br.dev.erick.scamradar.analysis.AnalysisFigures;
import br.dev.erick.scamradar.analysis.AnalysisFigures.MonthVerdict;
import br.dev.erick.scamradar.analysis.AnalysisQueries;
import br.dev.erick.scamradar.analysis.ScamTypes;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import br.dev.erick.scamradar.family.dto.DashboardResponse;
import br.dev.erick.scamradar.family.dto.DashboardResponse.BrandFigure;
import br.dev.erick.scamradar.family.dto.DashboardResponse.Month;
import br.dev.erick.scamradar.family.dto.DashboardResponse.ScamTypeFigure;
import br.dev.erick.scamradar.family.model.HelpAnswer;
import br.dev.erick.scamradar.family.repository.HelpRequestRepository;
import br.dev.erick.scamradar.shared.exception.ForbiddenException;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The guardian's dashboard (RF41): the family's analyses per month and verdict, the scams avoided (help requests the
 * guardian answered "É golpe"), the scam types and the most imitated brands. Counts only, never a message.
 */
@Service
public class DashboardService {

    static final int MAX_MONTHS = 12;
    static final int TOP_BRANDS = 5;

    private final AnalysisQueries analyses;
    private final HelpRequestRepository requests;
    private final Clock clock;

    public DashboardService(AnalysisQueries analyses, HelpRequestRepository requests, Clock clock) {
        this.analyses = analyses;
        this.requests = requests;
        this.clock = clock;
    }

    /** The current month and the ones before it, up to a year. */
    @Transactional(readOnly = true)
    public DashboardResponse dashboard(CurrentUser user, int months) {
        if (!user.guardian()) {
            throw new ForbiddenException("Só o guardião vê o painel da família.");
        }
        ZoneId zone = clock.getZone();
        YearMonth current = YearMonth.now(clock);
        YearMonth first = current.minusMonths(Math.clamp(months, 1, MAX_MONTHS) - 1L);
        Instant from = first.atDay(1).atStartOfDay(zone).toInstant();

        AnalysisFigures figures = analyses.figuresSince(from, TOP_BRANDS);
        Map<YearMonth, Map<Verdict, Long>> verdicts = new HashMap<>();
        for (MonthVerdict row : figures.verdicts()) {
            verdicts.computeIfAbsent(row.month(), month -> new EnumMap<>(Verdict.class))
                    .merge(row.verdict(), row.count(), Long::sum);
        }
        Map<YearMonth, Long> avoided = requests.answeredSince(HelpAnswer.SCAM, from).stream()
                .collect(Collectors.groupingBy(at -> YearMonth.from(at.atZone(zone)), Collectors.counting()));

        List<Month> rows = new ArrayList<>();
        for (YearMonth month = first; !month.isAfter(current); month = month.plusMonths(1)) {
            Map<Verdict, Long> counts = verdicts.getOrDefault(month, Map.of());
            rows.add(new Month(
                    month.toString(),
                    counts.getOrDefault(Verdict.NO_SIGNS, 0L),
                    counts.getOrDefault(Verdict.SUSPICIOUS, 0L),
                    counts.getOrDefault(Verdict.LIKELY_SCAM, 0L),
                    counts.getOrDefault(Verdict.INCONCLUSIVE, 0L),
                    avoided.getOrDefault(month, 0L)));
        }
        List<ScamTypeFigure> scamTypes = figures.scamTypes().stream()
                .map(count -> new ScamTypeFigure(
                        count.type().name(), ScamTypes.of(count.type()).title(), count.count()))
                .toList();
        List<BrandFigure> brands = figures.brands().stream()
                .map(count -> new BrandFigure(count.brand(), count.count()))
                .toList();
        return new DashboardResponse(rows, scamTypes, brands);
    }
}
