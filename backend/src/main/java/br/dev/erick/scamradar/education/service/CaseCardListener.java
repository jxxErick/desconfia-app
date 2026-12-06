package br.dev.erick.scamradar.education.service;

import br.dev.erick.scamradar.analysis.AnalysisCompleted;
import br.dev.erick.scamradar.analysis.AnalysisPurged;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * A suspicious or worse result becomes a draft quiz card for the guardians to review (RF39), and leaves with the
 * message when retention erases it (RF44). Runs after the analysis is saved; a restart in between runs it again, once.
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

    /** Retention erased the message (RF44): the draft keeps its text, masked, so it goes too. */
    @ApplicationModuleListener
    void on(AnalysisPurged purged) {
        cases.discardDraftOf(purged.analysisId());
    }
}
