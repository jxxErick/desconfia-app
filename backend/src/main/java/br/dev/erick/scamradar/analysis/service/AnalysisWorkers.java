package br.dev.erick.scamradar.analysis.service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

/**
 * Virtual threads for the pipeline and its detectors. Kept inside a component (not an Executor bean) so it does not
 * replace Spring's own task executor.
 */
@Component
public class AnalysisWorkers implements AutoCloseable {

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public ExecutorService executor() {
        return executor;
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
