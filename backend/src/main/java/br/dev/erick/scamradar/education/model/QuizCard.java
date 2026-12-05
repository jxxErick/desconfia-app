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
import java.util.Objects;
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

    /** A catalog card goes straight into the quiz. */
    public static QuizCard seed(SeedCard seed, Instant now) {
        return new QuizCard(seed, now);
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
}
