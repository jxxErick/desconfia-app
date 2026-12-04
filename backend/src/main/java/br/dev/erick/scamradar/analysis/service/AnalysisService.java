package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.config.AnalysisProperties;
import br.dev.erick.scamradar.analysis.dto.AnalysisCreated;
import br.dev.erick.scamradar.analysis.dto.AnalysisResponse;
import br.dev.erick.scamradar.analysis.dto.CreateAnalysisRequest;
import br.dev.erick.scamradar.analysis.dto.FileContent;
import br.dev.erick.scamradar.analysis.dto.HistoryPage;
import br.dev.erick.scamradar.analysis.dto.UploadedFile;
import br.dev.erick.scamradar.analysis.model.Analysis;
import br.dev.erick.scamradar.analysis.model.AnalysisSource;
import br.dev.erick.scamradar.analysis.model.ContentHash;
import br.dev.erick.scamradar.analysis.model.StoredFile;
import br.dev.erick.scamradar.analysis.spi.Submission;
import br.dev.erick.scamradar.analysis.spi.SubmittedFile;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** What the screens can do with analyses: send, follow live, read, list and delete (RF02, RF07, RF13, RF14). */
@Service
public class AnalysisService {

    static final int MAX_TEXT = 20_000;

    private final AnalysisRecorder recorder;
    private final AnalysisReader reader;
    private final AnalysisPipeline pipeline;
    private final AnalysisEvents events;
    private final AnalysisUploads uploads;
    private final AnalysisProperties properties;
    private final Clock clock;

    public AnalysisService(
            AnalysisRecorder recorder,
            AnalysisReader reader,
            AnalysisPipeline pipeline,
            AnalysisEvents events,
            AnalysisUploads uploads,
            AnalysisProperties properties,
            Clock clock) {
        this.recorder = recorder;
        this.reader = reader;
        this.pipeline = pipeline;
        this.events = events;
        this.uploads = uploads;
        this.properties = properties;
        this.clock = clock;
    }

    public AnalysisCreated create(CurrentUser user, CreateAnalysisRequest request, AnalysisSource source) {
        return start(user, request.text().strip(), List.of(), source);
    }

    /** Text and files from the camera, the gallery or the share sheet (RF02). */
    public AnalysisCreated upload(CurrentUser user, @Nullable String text, List<UploadedFile> files) {
        String typed = text == null ? "" : text.strip();
        if (typed.isEmpty() && files.isEmpty()) {
            throw new BusinessException("Cole uma mensagem ou escolha um print, uma foto ou um PDF para analisar.");
        }
        if (typed.length() > MAX_TEXT) {
            throw new BusinessException("Texto grande demais (máximo de 20 mil caracteres)");
        }
        return start(user, typed, uploads.check(files), AnalysisSource.UPLOAD);
    }

    public AnalysisResponse get(CurrentUser user, UUID id) {
        return reader.responseFor(user, id);
    }

    public FileContent file(CurrentUser user, UUID id, long fileId) {
        StoredFile file = reader.visibleFile(user, id, fileId);
        return new FileContent(file.name(), file.type().mediaType(), uploads.read(file.path()));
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
        uploads.discard(id);
    }

    private AnalysisCreated start(CurrentUser user, String text, List<SubmittedFile> files, AnalysisSource source) {
        UUID id = UUID.randomUUID();
        // bytes first: a failed insert leaves only a folder to clean, never a row pointing to nothing
        List<StoredFile> stored = uploads.store(id, files);
        Instant now = clock.instant();
        var analysis = new Analysis(
                id,
                user.id(),
                user.name(),
                source,
                text,
                ContentHash.of(text, stored),
                now,
                now.plus(Duration.ofDays(properties.retentionDays())));
        stored.forEach(analysis::addFile);
        try {
            recorder.create(analysis);
        } catch (RuntimeException e) {
            uploads.discard(id);
            throw e;
        }
        pipeline.start(id, new Submission(text, files));
        return new AnalysisCreated(id);
    }
}
