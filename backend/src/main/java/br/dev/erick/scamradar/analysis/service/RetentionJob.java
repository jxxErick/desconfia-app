package br.dev.erick.scamradar.analysis.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs retention (RF44) a few minutes after the start and then every hour: a home computer may be off at night, and a
 * run with nothing due is one indexed query.
 */
@Component
@ConditionalOnBooleanProperty(name = "scamradar.jobs.enabled", matchIfMissing = true)
public class RetentionJob {

    private final RetentionService retention;

    public RetentionJob(RetentionService retention) {
        this.retention = retention;
    }

    @Scheduled(initialDelayString = "PT3M", fixedDelayString = "PT1H")
    public void run() {
        retention.purgeDue();
    }
}
