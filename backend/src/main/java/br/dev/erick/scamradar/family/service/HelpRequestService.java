package br.dev.erick.scamradar.family.service;

import br.dev.erick.scamradar.analysis.AnalysisOverview;
import br.dev.erick.scamradar.analysis.AnalysisQueries;
import br.dev.erick.scamradar.analysis.ScamTypes;
import br.dev.erick.scamradar.family.HelpAnswered;
import br.dev.erick.scamradar.family.HelpRequested;
import br.dev.erick.scamradar.family.dto.AnswerHelpRequest;
import br.dev.erick.scamradar.family.dto.AskHelpRequest;
import br.dev.erick.scamradar.family.dto.HelpRequestResponse;
import br.dev.erick.scamradar.family.dto.OpenCount;
import br.dev.erick.scamradar.family.model.HelpAnswer;
import br.dev.erick.scamradar.family.model.HelpRequest;
import br.dev.erick.scamradar.family.model.HelpStatus;
import br.dev.erick.scamradar.family.repository.HelpRequestRepository;
import br.dev.erick.scamradar.identity.FamilyDirectory;
import br.dev.erick.scamradar.identity.FamilyMember;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import br.dev.erick.scamradar.shared.exception.ForbiddenException;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Help requests (RF32, RF33). Protected members ask about their own analyses, guardians answer; the rule lives here,
 * not only on the routes.
 */
@Service
public class HelpRequestService {

    private static final Limit PAGE = Limit.of(50);
    private static final String SOMEONE = "Alguém da família";

    private final HelpRequestRepository requests;
    private final AnalysisQueries analyses;
    private final FamilyDirectory family;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public HelpRequestService(
            HelpRequestRepository requests,
            AnalysisQueries analyses,
            FamilyDirectory family,
            ApplicationEventPublisher events,
            Clock clock) {
        this.requests = requests;
        this.analyses = analyses;
        this.family = family;
        this.events = events;
        this.clock = clock;
    }

    /** "Perguntar pro guardião": one request per analysis; asking again only updates the note. */
    @Transactional
    public HelpRequestResponse ask(CurrentUser user, UUID analysisId, AskHelpRequest body) {
        if (user.guardian()) {
            throw new BusinessException("Quem responde os pedidos de ajuda é você: use a caixa de pedidos.");
        }
        AnalysisOverview analysis =
                analyses.visibleTo(user, analysisId).orElseThrow(() -> NotFoundException.of("a análise"));
        String note = blankToNull(body.note());
        Optional<HelpRequest> existing = requests.findByAnalysisId(analysisId);
        if (existing.isPresent()) {
            existing.get().askAgain(note);
            return response(existing.get(), analysis);
        }
        HelpRequest created = requests.save(HelpRequest.asked(analysisId, user.id(), note, clock.instant()));
        events.publishEvent(new HelpRequested(created.id()));
        return response(created, analysis);
    }

    /** The result of a protected member came out suspicious or worse and they ask on their own. */
    @Transactional
    public void askOnTheirOwn(UUID analysisId, long requesterId) {
        if (requests.findByAnalysisId(analysisId).isPresent()) {
            return;
        }
        HelpRequest created = requests.save(HelpRequest.automatic(analysisId, requesterId, clock.instant()));
        events.publishEvent(new HelpRequested(created.id()));
    }

    @Transactional
    public HelpRequestResponse answer(CurrentUser guardian, long id, AnswerHelpRequest body) {
        if (!guardian.guardian()) {
            throw new ForbiddenException("Só o guardião responde os pedidos de ajuda.");
        }
        HelpRequest request = requests.findById(id).orElseThrow(() -> NotFoundException.of("o pedido de ajuda"));
        request.answer(guardian.id(), body.answer(), blankToNull(body.note()), clock.instant());
        events.publishEvent(new HelpAnswered(request.id()));
        return response(request);
    }

    /** Guardians see the family's requests; protected members see their own. */
    @Transactional(readOnly = true)
    public List<HelpRequestResponse> list(CurrentUser user, @Nullable HelpStatus status) {
        List<HelpRequest> found;
        if (user.guardian()) {
            found = status == null
                    ? requests.findAllByOrderByCreatedAtDesc(PAGE)
                    : requests.findByStatusOrderByCreatedAtDesc(status, PAGE);
        } else {
            found = requests.findByRequesterIdOrderByCreatedAtDesc(user.id(), PAGE).stream()
                    .filter(request -> status == null || request.status() == status)
                    .toList();
        }
        return found.stream().map(this::response).toList();
    }

    /** The request about one analysis, for the result page. */
    @Transactional(readOnly = true)
    public Optional<HelpRequestResponse> forAnalysis(CurrentUser user, UUID analysisId) {
        AnalysisOverview analysis =
                analyses.visibleTo(user, analysisId).orElseThrow(() -> NotFoundException.of("a análise"));
        return requests.findByAnalysisId(analysisId).map(request -> response(request, analysis));
    }

    @Transactional(readOnly = true)
    public OpenCount openCount(CurrentUser user) {
        return new OpenCount(user.guardian() ? requests.countByStatus(HelpStatus.OPEN) : 0);
    }

    private HelpRequestResponse response(HelpRequest request) {
        return response(request, analyses.overview(request.analysisId()).orElse(null));
    }

    private HelpRequestResponse response(HelpRequest request, @Nullable AnalysisOverview analysis) {
        HelpAnswer answer = request.answer();
        Long answeredBy = request.answeredBy();
        return new HelpRequestResponse(
                request.id(),
                request.analysisId(),
                nameOf(request.requesterId()),
                request.automatic(),
                request.note(),
                request.status().name(),
                answer == null ? null : answer.name(),
                answer == null ? null : answer.label(),
                request.answerNote(),
                answeredBy == null ? null : nameOf(answeredBy),
                request.createdAt(),
                request.answeredAt(),
                analysis == null || analysis.verdict() == null
                        ? null
                        : analysis.verdict().name(),
                analysis == null ? null : analysis.score(),
                analysis == null || analysis.scamType() == null
                        ? null
                        : ScamTypes.of(analysis.scamType()).title(),
                analysis == null ? null : analysis.excerpt());
    }

    private String nameOf(long memberId) {
        return family.member(memberId).map(FamilyMember::name).orElse(SOMEONE);
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
