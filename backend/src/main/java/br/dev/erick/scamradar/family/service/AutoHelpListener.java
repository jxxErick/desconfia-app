package br.dev.erick.scamradar.family.service;

import br.dev.erick.scamradar.analysis.AnalysisCompleted;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import br.dev.erick.scamradar.identity.FamilyDirectory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Asks the guardian on the member's behalf when a result is suspicious or worse (RF32), for protected members with
 * automatic help on. Runs after the analysis is saved; a restart in between sends it again (RNF07).
 */
@Component
class AutoHelpListener {

    private final FamilyDirectory family;
    private final HelpRequestService helpRequests;

    AutoHelpListener(FamilyDirectory family, HelpRequestService helpRequests) {
        this.family = family;
        this.helpRequests = helpRequests;
    }

    @ApplicationModuleListener
    void on(AnalysisCompleted completed) {
        if (completed.verdict() != Verdict.SUSPICIOUS && completed.verdict() != Verdict.LIKELY_SCAM) {
            return;
        }
        family.member(completed.userId())
                .filter(member -> !member.guardian() && member.autoHelp())
                .ifPresent(member -> helpRequests.askOnTheirOwn(completed.analysisId(), member.id()));
    }
}
