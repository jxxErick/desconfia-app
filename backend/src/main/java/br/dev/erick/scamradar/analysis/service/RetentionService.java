package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.config.AnalysisProperties;
import br.dev.erick.scamradar.analysis.dto.RetentionRequest;
import br.dev.erick.scamradar.analysis.dto.RetentionResponse;
import br.dev.erick.scamradar.analysis.repository.AnalysisRepository;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import br.dev.erick.scamradar.shared.service.SettingService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * How long the family's messages keep their raw content (RF44). The guardian picks the days, each analysis gets its
 * purge date from them, and the job erases the text, the prints and the x-rays of the ones due; the verdict, the
 * signals and the dashboard's numbers stay. Logs carry counts, never content.
 */
@Service
public class RetentionService {

    static final String DAYS = "retention.days";
    static final List<Integer> OPTIONS = List.of(30, 90, 180, 365);
    static final int PER_RUN = 500;

    private static final Logger log = LoggerFactory.getLogger(RetentionService.class);

    private final SettingService settings;
    private final AnalysisRepository analyses;
    private final AnalysisRecorder recorder;
    private final AnalysisUploads uploads;
    private final AnalysisProperties properties;
    private final Clock clock;

    public RetentionService(
            SettingService settings,
            AnalysisRepository analyses,
            AnalysisRecorder recorder,
            AnalysisUploads uploads,
            AnalysisProperties properties,
            Clock clock) {
        this.settings = settings;
        this.analyses = analyses;
        this.recorder = recorder;
        this.uploads = uploads;
        this.properties = properties;
        this.clock = clock;
    }

    public int days() {
        return settings.number(DAYS, properties.retentionDays());
    }

    /** When an analysis created now loses its raw content. */
    public Instant purgeAt(Instant createdAt) {
        return createdAt.plus(Duration.ofDays(days()));
    }

    @Transactional(readOnly = true)
    public RetentionResponse status() {
        Instant now = clock.instant();
        List<RetentionResponse.Option> options = OPTIONS.stream()
                .map(option -> new RetentionResponse.Option(
                        option, analyses.countKeptCreatedBefore(now.minus(Duration.ofDays(option)))))
                .toList();
        return new RetentionResponse(days(), options);
    }

    /** The new period also moves the date of every analysis that still has its content. */
    @Transactional
    public RetentionResponse update(RetentionRequest request) {
        int days = request.days();
        if (!OPTIONS.contains(days)) {
            throw new BusinessException("Escolha 30, 90, 180 ou 365 dias.");
        }
        settings.put(DAYS, Integer.toString(days));
        int rescheduled = analyses.reschedulePurge(days);
        log.info("Retention set to {} days by a guardian ({} analyses rescheduled)", days, rescheduled);
        return status();
    }

    /**
     * Erases what is due, up to {@link #PER_RUN} analyses (the next run takes the rest), each in its own transaction.
     * The files leave the disk first: an analysis whose folder would not go keeps everything and is tried again at the
     * next run.
     *
     * @return how many analyses were erased
     */
    public int purgeDue() {
        int purged = 0;
        int failed = 0;
        for (UUID id : analyses.duePurge(clock.instant(), Limit.of(PER_RUN))) {
            if (uploads.discard(id)) {
                recorder.purge(id);
                purged++;
            } else {
                failed++;
            }
        }
        if (purged > 0 || failed > 0) {
            log.info("Retention erased {} analyses ({} left for the next run)", purged, failed);
        }
        return purged;
    }
}
