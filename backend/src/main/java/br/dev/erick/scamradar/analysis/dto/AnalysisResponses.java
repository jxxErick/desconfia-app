package br.dev.erick.scamradar.analysis.dto;

import br.dev.erick.scamradar.analysis.ScamTypes;
import br.dev.erick.scamradar.analysis.model.Analysis;
import br.dev.erick.scamradar.analysis.model.AnalysisFile;
import br.dev.erick.scamradar.analysis.model.AnalysisSignal;
import br.dev.erick.scamradar.analysis.model.DetectorRun;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

/** Maps an analysis to what the API returns (no entity ever leaves the module). */
public final class AnalysisResponses {

    private static final int PREVIEW_LENGTH = 90;

    private AnalysisResponses() {}

    public static AnalysisResponse of(Analysis analysis, JsonMapper json) {
        List<SignalResponse> signals = analysis.signals().stream()
                .map(AnalysisSignal::toSignal)
                .sorted(Comparator.comparing((br.dev.erick.scamradar.analysis.spi.Signal signal) -> signal.severity())
                        .reversed())
                .map(SignalResponse::of)
                .toList();
        List<FindingResponse> findings = analysis.findings().stream()
                .map(finding -> new FindingResponse(finding.kind(), json.readTree(finding.payload())))
                .toList();
        int notChecked =
                (int) analysis.runs().stream().filter(DetectorRun::notChecked).count();
        List<FileResponse> files = analysis.files().stream()
                .map(file -> new FileResponse(file.id(), file.name(), file.mediaType(), file.size()))
                .toList();
        ScamType scamType = analysis.scamType();
        return new AnalysisResponse(
                analysis.id(),
                analysis.status().name(),
                analysis.source().name(),
                analysis.ownerName(),
                analysis.contentText(),
                files,
                analysis.score(),
                analysis.verdict() == null ? null : analysis.verdict().name(),
                VerdictLabels.of(analysis.verdict()),
                scamType == null ? null : scamType.name(),
                scamTitle(scamType),
                analysis.summary(),
                analysis.whatToDo(),
                analysis.aiUsed(),
                signals,
                findings,
                notChecked,
                analysis.createdAt(),
                analysis.completedAt(),
                analysis.purgedAt());
    }

    public static AnalysisSummary summary(Analysis analysis) {
        return new AnalysisSummary(
                analysis.id(),
                analysis.ownerName(),
                analysis.status().name(),
                analysis.score(),
                analysis.verdict() == null ? null : analysis.verdict().name(),
                VerdictLabels.of(analysis.verdict()),
                scamTitle(analysis.scamType()),
                preview(analysis),
                analysis.createdAt());
    }

    // a print with only a QR code has no text: the list shows the file names instead
    private static String preview(Analysis analysis) {
        String text = analysis.contentText();
        List<AnalysisFile> files = analysis.files();
        if (text != null && text.isBlank() && !files.isEmpty()) {
            return "📎 "
                    + String.join(", ", files.stream().map(AnalysisFile::name).toList());
        }
        return preview(text);
    }

    private static @Nullable String scamTitle(@Nullable ScamType type) {
        return type == null || type == ScamType.GENERIC
                ? null
                : ScamTypes.of(type).title();
    }

    private static String preview(@Nullable String text) {
        if (text == null) {
            return "(texto já apagado)";
        }
        String oneLine = text.replaceAll("\\s+", " ").strip();
        return oneLine.length() <= PREVIEW_LENGTH ? oneLine : oneLine.substring(0, PREVIEW_LENGTH - 1) + "…";
    }
}
