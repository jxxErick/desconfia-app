package br.dev.erick.scamradar.education.service;

import br.dev.erick.scamradar.analysis.AnalysisCase;
import br.dev.erick.scamradar.analysis.AnalysisQueries;
import br.dev.erick.scamradar.analysis.ScamTypes;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import br.dev.erick.scamradar.education.dto.CaseCardRequest;
import br.dev.erick.scamradar.education.dto.CaseCardResponse;
import br.dev.erick.scamradar.education.dto.DraftCount;
import br.dev.erick.scamradar.education.model.CardOrigin;
import br.dev.erick.scamradar.education.model.CardStatus;
import br.dev.erick.scamradar.education.model.Leftover;
import br.dev.erick.scamradar.education.model.PiiMasker;
import br.dev.erick.scamradar.education.model.QuizCard;
import br.dev.erick.scamradar.education.repository.QuizCardRepository;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import br.dev.erick.scamradar.shared.exception.ForbiddenException;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Real cases of the family as quiz cards (RF39). A suspicious result becomes a masked draft that only guardians see
 * (they already see every analysis of the family); a guardian edits it, puts it into the quiz or deletes it. Into the
 * quiz only without a phone, document, e-mail or Pix code left. Logs carry ids, never the text.
 */
@Service
public class CaseCardService {

    /** Shorter or longer than this makes a poor card (a stray link, a whole screenshot read by OCR). */
    static final int MIN_TEXT = 15;

    static final int MAX_TEXT = 700;
    static final int MAX_EXPLANATION = 1000;

    private static final Logger log = LoggerFactory.getLogger(CaseCardService.class);

    /** The opening of the result, which the quiz already says ("É golpe: ..."). */
    private static final Pattern RESULT_OPENING =
            Pattern.compile("^(Isto tem cara de golpe \\([^)]*\\)\\.|Há sinais de golpe aqui\\.)\\s*");

    private final QuizCardRepository cards;
    private final AnalysisQueries analyses;
    private final Clock clock;

    public CaseCardService(QuizCardRepository cards, AnalysisQueries analyses, Clock clock) {
        this.cards = cards;
        this.analyses = analyses;
        this.clock = clock;
    }

    /** One draft per analysis and per masked text: the same scam sent twice is one card. */
    @Transactional
    public void draftFrom(UUID analysisId) {
        Optional<AnalysisCase> found = analyses.caseOf(analysisId);
        if (found.isEmpty() || cards.existsByAnalysisId(analysisId)) {
            return;
        }
        AnalysisCase source = found.get();
        String original = source.text();
        if (original == null || !flagged(source.verdict())) {
            return;
        }
        String text = PiiMasker.mask(original.strip());
        if (text.length() < MIN_TEXT || text.length() > MAX_TEXT || cards.existsByText(text)) {
            return;
        }
        cards.save(QuizCard.draftOf(analysisId, text, source.scamType(), explanationOf(source), clock.instant()));
        log.info("Quiz: draft card from analysis {}", analysisId);
    }

    /** Only the draft: a card already in the quiz lost its link to the analysis when it was approved. */
    @Transactional
    public void discardDraftOf(UUID analysisId) {
        if (cards.deleteByAnalysisIdAndStatus(analysisId, CardStatus.DRAFT) > 0) {
            log.info("Quiz: draft card of analysis {} discarded by retention", analysisId);
        }
    }

    /** Drafts first, then the cards already in the quiz; the newest first in each. */
    @Transactional(readOnly = true)
    public List<CaseCardResponse> list(CurrentUser user) {
        requireGuardian(user);
        return cards.findByOriginOrderByCreatedAtDescIdDesc(CardOrigin.CASE).stream()
                .sorted(Comparator.comparing(QuizCard::playable))
                .map(CaseCardResponse::of)
                .toList();
    }

    @Transactional(readOnly = true)
    public DraftCount draftCount(CurrentUser user) {
        requireGuardian(user);
        return new DraftCount(cards.countByOriginAndStatus(CardOrigin.CASE, CardStatus.DRAFT));
    }

    /** A draft may be saved half done; a card already in the quiz must stay clean. */
    @Transactional
    public CaseCardResponse edit(CurrentUser user, long id, CaseCardRequest body) {
        requireGuardian(user);
        QuizCard card = caseCard(id);
        card.edit(body.text().strip(), body.scam(), body.explanation().strip());
        if (card.playable()) {
            requireClean(card);
        }
        return CaseCardResponse.of(card);
    }

    @Transactional
    public CaseCardResponse approve(CurrentUser user, long id) {
        requireGuardian(user);
        QuizCard card = caseCard(id);
        requireClean(card);
        if (!card.playable()) {
            card.approve(user.id(), clock.instant());
            log.info("Quiz: case card {} approved", id);
        }
        return CaseCardResponse.of(card);
    }

    /** Out of the quiz, with the answers given to it. */
    @Transactional
    public void delete(CurrentUser user, long id) {
        requireGuardian(user);
        cards.delete(caseCard(id));
    }

    private QuizCard caseCard(long id) {
        return cards.findById(id).filter(QuizCard::fromCase).orElseThrow(() -> NotFoundException.of("o caso"));
    }

    private static boolean flagged(@Nullable Verdict verdict) {
        return verdict == Verdict.SUSPICIOUS || verdict == Verdict.LIKELY_SCAM;
    }

    /** The reason the result gave, masked too; without one, how the scam works. */
    private static String explanationOf(AnalysisCase source) {
        String summary = source.summary();
        String reason =
                summary == null ? "" : RESULT_OPENING.matcher(summary.strip()).replaceFirst("");
        if (reason.isBlank()) {
            ScamType type = source.scamType();
            reason = ScamTypes.of(type == null ? ScamType.GENERIC : type).howItWorks();
        }
        String masked = PiiMasker.mask(reason);
        return masked.length() <= MAX_EXPLANATION ? masked : masked.substring(0, MAX_EXPLANATION - 1) + "…";
    }

    private static void requireClean(QuizCard card) {
        Set<Leftover> leftovers = card.leftovers();
        if (!leftovers.isEmpty()) {
            throw new BusinessException("Ainda tem "
                    + inWords(leftovers.stream().map(Leftover::label).toList())
                    + " na carta. Troque por "
                    + inWords(leftovers.stream().map(Leftover::placeholder).toList())
                    + " antes de pôr no quiz.");
        }
    }

    /** "um telefone", "um telefone e um e-mail", "um telefone, um CPF ou CNPJ e um e-mail". */
    static String inWords(List<String> items) {
        if (items.size() == 1) {
            return items.getFirst();
        }
        return String.join(", ", items.subList(0, items.size() - 1)) + " e " + items.getLast();
    }

    private static void requireGuardian(CurrentUser user) {
        if (!user.guardian()) {
            throw new ForbiddenException("Só o guardião revisa os casos reais.");
        }
    }
}
