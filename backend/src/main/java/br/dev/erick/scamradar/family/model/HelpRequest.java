package br.dev.erick.scamradar.family.model;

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
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** "Is this a scam?" from a protected member to the guardians, about one analysis (RF32, RF33). */
@Entity
@Table(name = "help_request")
public class HelpRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(name = "analysis_id", nullable = false)
    private UUID analysisId;

    @Column(name = "requester_id", nullable = false)
    private long requesterId;

    @Column(nullable = false)
    private boolean automatic;

    private @Nullable String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HelpStatus status;

    @Enumerated(EnumType.STRING)
    private @Nullable HelpAnswer answer;

    @Column(name = "answer_note")
    private @Nullable String answerNote;

    @Column(name = "answered_by")
    private @Nullable Long answeredBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "answered_at")
    private @Nullable Instant answeredAt;

    protected HelpRequest() {}

    private HelpRequest(UUID analysisId, long requesterId, boolean automatic, @Nullable String note, Instant now) {
        this.analysisId = analysisId;
        this.requesterId = requesterId;
        this.automatic = automatic;
        this.note = note;
        this.status = HelpStatus.OPEN;
        this.createdAt = now;
    }

    /** The member tapped "Perguntar pro guardião". */
    public static HelpRequest asked(UUID analysisId, long requesterId, @Nullable String note, Instant now) {
        return new HelpRequest(analysisId, requesterId, false, note, now);
    }

    /** The result came out suspicious or worse and the member asks on their own (configurable per member). */
    public static HelpRequest automatic(UUID analysisId, long requesterId, Instant now) {
        return new HelpRequest(analysisId, requesterId, true, null, now);
    }

    /** Asking again keeps one request per analysis; a new note replaces the old one. */
    public void askAgain(@Nullable String note) {
        this.automatic = false;
        if (note != null) {
            this.note = note;
        }
    }

    /** A guardian may change their mind: the last answer counts. */
    public void answer(long guardianId, HelpAnswer answer, @Nullable String note, Instant now) {
        this.status = HelpStatus.ANSWERED;
        this.answer = answer;
        this.answerNote = note;
        this.answeredBy = guardianId;
        this.answeredAt = now;
    }

    public long id() {
        return Objects.requireNonNull(id, "help request not saved yet");
    }

    public UUID analysisId() {
        return analysisId;
    }

    public long requesterId() {
        return requesterId;
    }

    public boolean automatic() {
        return automatic;
    }

    public @Nullable String note() {
        return note;
    }

    public HelpStatus status() {
        return status;
    }

    public @Nullable HelpAnswer answer() {
        return answer;
    }

    public @Nullable String answerNote() {
        return answerNote;
    }

    public @Nullable Long answeredBy() {
        return answeredBy;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public @Nullable Instant answeredAt() {
        return answeredAt;
    }
}
