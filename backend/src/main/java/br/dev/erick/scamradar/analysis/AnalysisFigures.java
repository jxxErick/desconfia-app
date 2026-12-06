package br.dev.erick.scamradar.analysis;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import java.time.YearMonth;
import java.util.List;

/**
 * What the family's analyses add up to since a day, for the guardian's dashboard (RF41). Months are calendar months in
 * the time zone of the app's clock.
 *
 * @param verdicts how many analyses got each verdict, per month (only the pairs that happened)
 * @param scamTypes the analyses flagged as suspicious or likely scam, per scam type, most first
 * @param brands the brands named or imitated by flagged analyses, most first: one count per analysis
 */
public record AnalysisFigures(List<MonthVerdict> verdicts, List<TypeCount> scamTypes, List<BrandCount> brands) {

    public AnalysisFigures {
        verdicts = List.copyOf(verdicts);
        scamTypes = List.copyOf(scamTypes);
        brands = List.copyOf(brands);
    }

    public record MonthVerdict(YearMonth month, Verdict verdict, long count) {}

    public record TypeCount(ScamType type, long count) {}

    public record BrandCount(String brand, long count) {}
}
