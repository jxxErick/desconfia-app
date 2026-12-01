package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.config.AnalysisProperties;
import br.dev.erick.scamradar.analysis.dto.AnalysisCreated;
import br.dev.erick.scamradar.analysis.dto.AnalysisResponse;
import br.dev.erick.scamradar.analysis.dto.CreateAnalysisRequest;
import br.dev.erick.scamradar.analysis.dto.HistoryPage;
import br.dev.erick.scamradar.analysis.model.Analysis;
import br.dev.erick.scamradar.analysis.model.AnalysisSource;
import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** What the screens can do with analyses: send, follow live, read, list and delete (RF07, RF13, RF14). */
@Service
public class AnalysisService {

    private final AnalysisRecorder recorder;
    private final AnalysisReader reader;
    private final AnalysisPipeline pipeline;
    private final AnalysisEvents events;
    private final AnalysisProperties properties;
    private final Clock clock;

    public AnalysisService(
            AnalysisRecorder recorder,
            AnalysisReader reader,
            AnalysisPipeline pipeline,
            AnalysisEvents events,
            AnalysisProperties properties,
            Clock clock) {
        this.recorder = recorder;
        this.reader = reader;
        this.pipeline = pipeline;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    public AnalysisCreated create(CurrentUser user, CreateAnalysisRequest request, AnalysisSource source) {
        String text = request.text().strip();
        Instant now = clock.instant();
        var analysis = new Analysis(
                UUID.randomUUID(),
                user.id(),
                user.name(),
                source,
                text,
                sha256(text),
                now,
                now.plus(Duration.ofDays(properties.retentionDays())));
        recorder.create(analysis);
        pipeline.start(analysis.id(), Submission.text(text));
        return new AnalysisCreated(analysis.id());
    }

    public AnalysisResponse get(CurrentUser user, UUID id) {
        return reader.responseFor(user, id);
    }

    public SseEmitter follow(CurrentUser user, UUID id) {
        reader.requireVisible(user, id);
        return events.subscribe(id);
    }

    public HistoryPage history(CurrentUser user, @Nullable Instant before, int size) {
        return reader.history(user, before, size);
    }

    public void delete(CurrentUser user, UUID id) {
        reader.requireVisible(user, id);
        recorder.delete(id);
    }

    private static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available", e);
        }
    }
}
