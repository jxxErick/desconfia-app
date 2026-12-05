package br.dev.erick.scamradar.education.service;

import br.dev.erick.scamradar.education.dto.AnswerRequest;
import br.dev.erick.scamradar.education.dto.AnswerResponse;
import br.dev.erick.scamradar.education.dto.QuizProgressResponse;
import br.dev.erick.scamradar.education.dto.QuizTurnResponse;
import br.dev.erick.scamradar.education.model.CardOrigin;
import br.dev.erick.scamradar.education.model.CardStatus;
import br.dev.erick.scamradar.education.model.QuizAnswer;
import br.dev.erick.scamradar.education.model.QuizCard;
import br.dev.erick.scamradar.education.model.QuizDeck;
import br.dev.erick.scamradar.education.model.QuizProgress;
import br.dev.erick.scamradar.education.model.SeedCard;
import br.dev.erick.scamradar.education.repository.QuizAnswerRepository;
import br.dev.erick.scamradar.education.repository.QuizCardRepository;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The "Golpe ou não?" quiz (RF38): every family member plays with their own history and streak. */
@Service
public class QuizService {

    private static final Logger log = LoggerFactory.getLogger(QuizService.class);

    private final QuizCardRepository cards;
    private final QuizAnswerRepository answers;
    private final Clock clock;

    public QuizService(QuizCardRepository cards, QuizAnswerRepository answers, Clock clock) {
        this.cards = cards;
        this.answers = answers;
        this.clock = clock;
    }

    /** Keeps the catalog cards in step with the YAML: new ones in, edited ones updated (answers kept), gone ones out. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seed() {
        Map<String, QuizCard> stored = new HashMap<>();
        cards.findByOrigin(CardOrigin.SEED).forEach(card -> stored.put(Objects.requireNonNull(card.seedKey()), card));
        int added = 0;
        for (SeedCard seed : SeedCards.all()) {
            QuizCard card = stored.remove(seed.key());
            if (card == null) {
                cards.save(QuizCard.seed(seed, clock.instant()));
                added++;
            } else {
                card.refresh(seed);
            }
        }
        cards.deleteAll(stored.values());
        if (added > 0 || !stored.isEmpty()) {
            log.info("Quiz catalog: {} cards added, {} removed", added, stored.size());
        }
    }

    /** The next card for this member; empty when there is no card to play. */
    @Transactional(readOnly = true)
    public Optional<QuizTurnResponse> next(CurrentUser user) {
        Map<Long, QuizCard> playable = cards.findByStatus(CardStatus.APPROVED).stream()
                .collect(Collectors.toMap(QuizCard::id, Function.identity()));
        List<QuizAnswer> history = history(user);
        return QuizDeck.next(playable.keySet(), history, ThreadLocalRandom.current())
                .map(id -> QuizTurnResponse.of(Objects.requireNonNull(playable.get(id)), QuizProgress.of(history)));
    }

    @Transactional
    public AnswerResponse answer(CurrentUser user, long cardId, AnswerRequest body) {
        QuizCard card =
                cards.findById(cardId).filter(QuizCard::playable).orElseThrow(() -> NotFoundException.of("a carta"));
        boolean saidScam = body.saidScam();
        answers.save(card.answer(user.id(), saidScam, clock.instant()));
        return AnswerResponse.of(card, card.answeredRightBy(saidScam), QuizProgress.of(history(user)));
    }

    @Transactional(readOnly = true)
    public QuizProgressResponse progress(CurrentUser user) {
        return QuizProgressResponse.of(QuizProgress.of(history(user)));
    }

    private List<QuizAnswer> history(CurrentUser user) {
        return answers.findByUserIdOrderByAnsweredAtAscIdAsc(user.id());
    }
}
