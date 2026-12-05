package br.dev.erick.scamradar.education.service;

import br.dev.erick.scamradar.analysis.AnalysisCompleted;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * A suspicious or worse result becomes a draft quiz card for the guardians to review (RF39). Runs after the analysis
 * is saved; a restart in between drafts it again, once.
 */
@Component
class CaseCardListener {

    private final CaseCardService cases;

    CaseCardListener(CaseCardService cases) {
        this.cases = cases;
    }

    @ApplicationModuleListener
    void on(AnalysisCompleted completed) {
        if (completed.verdict() == Verdict.SUSPICIOUS || completed.verdict() == Verdict.LIKELY_SCAM) {
            cases.draftFrom(completed.analysisId());
        }
    }
}
