package br.dev.erick.scamradar.education.model;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A card of the "Golpe ou não?" quiz (RF38): a message, the right answer and why. */
@Entity
@Table(name = "quiz_card")
public class QuizCard {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(name = "seed_key")
    private @Nullable String seedKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CardOrigin origin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CardStatus status;

    @Column(nullable = false)
    private String text;

    @Column(name = "is_scam", nullable = false)
    private boolean scam;

    @Enumerated(EnumType.STRING)
    @Column(name = "scam_type")
    private @Nullable ScamType scamType;

    @Column(nullable = false)
    private String explanation;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "approved_at")
    private @Nullable Instant approvedAt;

    /** The analysis a draft came from; cleared on approval, so the card no longer points to anyone's message. */
    @Column(name = "analysis_id")
    private @Nullable UUID analysisId;

    @Column(name = "approved_by")
    private @Nullable Long approvedBy;

    protected QuizCard() {}

    private QuizCard(SeedCard seed, Instant now) {
        this.seedKey = seed.key();
        this.origin = CardOrigin.SEED;
        this.status = CardStatus.APPROVED;
        this.text = seed.text();
        this.scam = seed.scam();
        this.scamType = seed.type();
        this.explanation = seed.explanation();
        this.createdAt = now;
        this.approvedAt = now;
    }

    private QuizCard(UUID analysisId, String text, @Nullable ScamType scamType, String explanation, Instant now) {
        this.origin = CardOrigin.CASE;
        this.status = CardStatus.DRAFT;
        this.analysisId = analysisId;
        this.text = text;
        this.scam = true;
        this.scamType = scamType;
        this.explanation = explanation;
        this.createdAt = now;
    }

    /** A catalog card goes straight into the quiz. */
    public static QuizCard seed(SeedCard seed, Instant now) {
        return new QuizCard(seed, now);
    }

    /** A suspicious real case, already masked, waiting for a guardian (RF39). */
    public static QuizCard draftOf(
            UUID analysisId, String maskedText, @Nullable ScamType scamType, String explanation, Instant now) {
        return new QuizCard(analysisId, maskedText, scamType, explanation, now);
    }

    /** The guardian's words: the text (masked by hand where needed), the right answer and why. */
    public void edit(String text, boolean scam, String explanation) {
        requireCase();
        this.text = text;
        this.scam = scam;
        this.explanation = explanation;
    }

    /** Into the quiz; the card stands on its own from now on, with no link to the analysis. */
    public void approve(long guardianId, Instant now) {
        requireCase();
        this.status = CardStatus.APPROVED;
        this.approvedAt = now;
        this.approvedBy = guardianId;
        this.analysisId = null;
    }

    public boolean fromCase() {
        return origin == CardOrigin.CASE;
    }

    /** Personal data still in the text or in the explanation; a case card goes into the quiz only without any. */
    public Set<Leftover> leftovers() {
        Set<Leftover> found = EnumSet.noneOf(Leftover.class);
        found.addAll(PiiMasker.leftovers(text));
        found.addAll(PiiMasker.leftovers(explanation));
        return found;
    }

    private void requireCase() {
        if (!fromCase()) {
            throw new IllegalStateException("catalog cards change only in education/quiz-cards.yml");
        }
    }

    /** The catalog changed the card: same card, so the answers already given stay. */
    public void refresh(SeedCard seed) {
        this.text = seed.text();
        this.scam = seed.scam();
        this.scamType = seed.type();
        this.explanation = seed.explanation();
    }

    public boolean playable() {
        return status == CardStatus.APPROVED;
    }

    public boolean answeredRightBy(boolean saidScam) {
        return saidScam == scam;
    }

    public QuizAnswer answer(long userId, boolean saidScam, Instant now) {
        return QuizAnswer.of(userId, id(), saidScam, answeredRightBy(saidScam), now);
    }

    public long id() {
        return Objects.requireNonNull(id, "quiz card not saved yet");
    }

    public @Nullable String seedKey() {
        return seedKey;
    }

    public CardOrigin origin() {
        return origin;
    }

    public CardStatus status() {
        return status;
    }

    public String text() {
        return text;
    }

    public boolean scam() {
        return scam;
    }

    public @Nullable ScamType scamType() {
        return scamType;
    }

    public String explanation() {
        return explanation;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public @Nullable Instant approvedAt() {
        return approvedAt;
    }

    public @Nullable UUID analysisId() {
        return analysisId;
    }

    public @Nullable Long approvedBy() {
        return approvedBy;
    }
}
