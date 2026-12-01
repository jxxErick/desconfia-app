package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.config.AnalysisProperties;
import br.dev.erick.scamradar.analysis.dto.AnalysisResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Live results (RF13): every event carries the whole current state, so a screen that connects late (or misses an
 * event) is always right. Events: snapshot, signal, verdict, explanation, done.
 */
@Component
public class AnalysisEvents {

    public static final String SNAPSHOT = "snapshot";
    public static final String SIGNAL = "signal";
    public static final String VERDICT = "verdict";
    public static final String EXPLANATION = "explanation";
    public static final String DONE = "done";

    private final Map<UUID, List<SseEmitter>> listeners = new ConcurrentHashMap<>();
    private final AnalysisReader reader;
    private final AnalysisProperties properties;

    public AnalysisEvents(AnalysisReader reader, AnalysisProperties properties) {
        this.reader = reader;
        this.properties = properties;
    }

    public SseEmitter subscribe(UUID id) {
        var emitter = new SseEmitter(properties.liveUpdatesTimeout().toMillis());
        List<SseEmitter> forAnalysis = listeners.computeIfAbsent(id, ignored -> new CopyOnWriteArrayList<>());
        forAnalysis.add(emitter);
        emitter.onCompletion(() -> forAnalysis.remove(emitter));
        emitter.onTimeout(() -> forAnalysis.remove(emitter));
        emitter.onError(error -> forAnalysis.remove(emitter));
        Optional<AnalysisResponse> snapshot = reader.response(id);
        snapshot.ifPresent(state -> send(emitter, SNAPSHOT, state));
        if (reader.isFinished(id)) {
            snapshot.ifPresent(state -> send(emitter, DONE, state));
            emitter.complete();
        }
        return emitter;
    }

    public void publish(UUID id, String event) {
        List<SseEmitter> forAnalysis = listeners.get(id);
        if (forAnalysis == null || forAnalysis.isEmpty()) {
            return;
        }
        reader.response(id).ifPresent(state -> forAnalysis.forEach(emitter -> send(emitter, event, state)));
    }

    /** Sends "done" and closes every stream of this analysis. */
    public void finish(UUID id) {
        publish(id, DONE);
        List<SseEmitter> forAnalysis = listeners.remove(id);
        if (forAnalysis != null) {
            forAnalysis.forEach(SseEmitter::complete);
        }
    }

    int listenersOf(UUID id) {
        return listeners.getOrDefault(id, List.of()).size();
    }

    private static void send(SseEmitter emitter, String event, AnalysisResponse state) {
        try {
            emitter.send(SseEmitter.event().name(event).data(state));
        } catch (IOException | IllegalStateException e) {
            emitter.completeWithError(e);
        }
    }
}
