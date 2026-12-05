package br.dev.erick.scamradar.education.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** One answer of a member to one card; the history makes the next card and the streak. */
@Entity
@Table(name = "quiz_answer")
public class QuizAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "card_id", nullable = false)
    private long cardId;

    @Column(name = "said_scam", nullable = false)
    private boolean saidScam;

    @Column(nullable = false)
    private boolean correct;

    @Column(name = "answered_at", nullable = false)
    private Instant answeredAt;

    protected QuizAnswer() {}

    private QuizAnswer(long userId, long cardId, boolean saidScam, boolean correct, Instant answeredAt) {
        this.userId = userId;
        this.cardId = cardId;
        this.saidScam = saidScam;
        this.correct = correct;
        this.answeredAt = answeredAt;
    }

    /** Use {@link QuizCard#answer}, which decides whether it is right; public for the deck tests. */
    public static QuizAnswer of(long userId, long cardId, boolean saidScam, boolean correct, Instant answeredAt) {
        return new QuizAnswer(userId, cardId, saidScam, correct, answeredAt);
    }

    public long id() {
        return Objects.requireNonNull(id, "quiz answer not saved yet");
    }

    public long userId() {
        return userId;
    }

    public long cardId() {
        return cardId;
    }

    public boolean saidScam() {
        return saidScam;
    }

    public boolean correct() {
        return correct;
    }

    public Instant answeredAt() {
        return answeredAt;
    }
}
