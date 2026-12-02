package br.dev.erick.scamradar.family.service;

import br.dev.erick.scamradar.analysis.AnalysisQueries;
import br.dev.erick.scamradar.family.HelpAnswered;
import br.dev.erick.scamradar.family.HelpRequested;
import br.dev.erick.scamradar.family.model.HelpRequest;
import br.dev.erick.scamradar.family.repository.HelpRequestRepository;
import br.dev.erick.scamradar.identity.FamilyDirectory;
import br.dev.erick.scamradar.identity.FamilyMember;
import br.dev.erick.scamradar.notification.Notifier;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * E-mails the guardians when someone asks for help, and the member when a guardian answers (RF34). A failed send
 * keeps the event pending, and the registry sends it again on restart (RNF07).
 */
@Component
class HelpNotifier {

    private static final Logger log = LoggerFactory.getLogger(HelpNotifier.class);

    private final HelpRequestRepository requests;
    private final AnalysisQueries analyses;
    private final FamilyDirectory family;
    private final HelpNotices notices;
    private final Notifier notifier;

    HelpNotifier(
            HelpRequestRepository requests,
            AnalysisQueries analyses,
            FamilyDirectory family,
            HelpNotices notices,
            Notifier notifier) {
        this.requests = requests;
        this.analyses = analyses;
        this.family = family;
        this.notices = notices;
        this.notifier = notifier;
    }

    @ApplicationModuleListener
    void on(HelpRequested requested) {
        Optional<HelpRequest> found = requests.findById(requested.helpRequestId());
        if (found.isEmpty()) {
            log.info("Help request {} is gone; nothing to send", requested.helpRequestId());
            return;
        }
        HelpRequest request = found.get();
        String requester =
                family.member(request.requesterId()).map(FamilyMember::name).orElse("Alguém da família");
        var analysis = analyses.overview(request.analysisId()).orElse(null);
        for (FamilyMember guardian : family.guardians()) {
            String email = guardian.email();
            if (email != null) {
                notifier.send(notices.requested(email, requester, request, analysis));
            }
        }
    }

    @ApplicationModuleListener
    void on(HelpAnswered answered) {
        Optional<HelpRequest> found = requests.findById(answered.helpRequestId());
        Long guardianId = found.map(HelpRequest::answeredBy).orElse(null);
        if (found.isEmpty() || guardianId == null) {
            return;
        }
        HelpRequest request = found.get();
        String guardian = family.member(guardianId).map(FamilyMember::name).orElse("Seu guardião");
        family.member(request.requesterId())
                .map(FamilyMember::email)
                .ifPresent(email -> notifier.send(notices.answered(email, guardian, request)));
    }
}
