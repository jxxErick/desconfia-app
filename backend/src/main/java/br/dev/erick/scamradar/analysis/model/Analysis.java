package br.dev.erick.scamradar.analysis.model;

import br.dev.erick.scamradar.analysis.spi.Explanation;
import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Verdict;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

/** One submission and everything that came out of it (RF14). */
@Entity
@Table(name = "analysis")
public class Analysis {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "owner_name", nullable = false)
    private String ownerName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AnalysisSource source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AnalysisStatus status;

    @Column(name = "content_text")
    private @Nullable String contentText;

    @Column(name = "content_sha256", nullable = false)
    private String contentSha256;

    private @Nullable Integer score;

    @Enumerated(EnumType.STRING)
    private @Nullable Verdict verdict;

    @Enumerated(EnumType.STRING)
    @Column(name = "scam_type")
    private @Nullable ScamType scamType;

    private @Nullable String summary;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "what_to_do", nullable = false, columnDefinition = "text[]")
    private List<String> whatToDo = new ArrayList<>();

    @Column(name = "ai_used", nullable = false)
    private boolean aiUsed;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private @Nullable Instant completedAt;

    @Column(name = "purge_at", nullable = false)
    private Instant purgeAt;

    @Column(name = "purged_at")
    private @Nullable Instant purgedAt;

    @OneToMany(mappedBy = "analysis", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<AnalysisSignal> signals = new ArrayList<>();

    @OneToMany(mappedBy = "analysis", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<AnalysisFinding> findings = new ArrayList<>();

    @OneToMany(mappedBy = "analysis", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<DetectorRun> runs = new ArrayList<>();

    @OneToMany(mappedBy = "analysis", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<AnalysisFile> files = new ArrayList<>();

    protected Analysis() {}

    public Analysis(
            UUID id,
            long userId,
            String ownerName,
            AnalysisSource source,
            String contentText,
            String contentSha256,
            Instant now,
            Instant purgeAt) {
        this.id = id;
        this.userId = userId;
        this.ownerName = ownerName;
        this.source = source;
        this.status = AnalysisStatus.RUNNING;
        this.contentText = contentText;
        this.contentSha256 = contentSha256;
        this.createdAt = now;
        this.purgeAt = purgeAt;
    }

    public void recordText(String evidenceText) {
        this.contentText = evidenceText;
    }

    public void addSignal(String detectorId, br.dev.erick.scamradar.analysis.spi.Signal signal) {
        signals.add(new AnalysisSignal(this, detectorId, signal));
    }

    public void addFinding(String kind, String payloadJson) {
        findings.add(new AnalysisFinding(this, kind, payloadJson));
    }

    public void addRun(String detectorId, DetectorRunStatus status, long millis) {
        runs.add(new DetectorRun(this, detectorId, status, millis));
    }

    /** Files are numbered in the order they were sent. */
    public void addFile(StoredFile file) {
        files.add(new AnalysisFile(
                this, files.size() + 1, file.name(), file.type(), file.size(), file.sha256(), file.path()));
    }

    /** The verdict so far: the screen shows it while slower checks (the AI) still run. */
    public void updateVerdict(RiskAssessment assessment, Explanation explanation) {
        this.score = assessment.score();
        this.verdict = assessment.verdict();
        this.scamType = assessment.scamType();
        this.summary = explanation.summary();
        this.whatToDo = new ArrayList<>(explanation.whatToDo());
        this.aiUsed = this.aiUsed || explanation.writtenByAi();
    }

    public void complete(RiskAssessment assessment, Explanation explanation, Instant now) {
        updateVerdict(assessment, explanation);
        this.status = AnalysisStatus.DONE;
        this.completedAt = now;
    }

    /** The text went (or is about to go) to the AI: the screen says so from now on (RF30). */
    public void markAiUsed() {
        this.aiUsed = true;
    }

    public void fail(Instant now) {
        this.status = AnalysisStatus.FAILED;
        this.verdict = Verdict.INCONCLUSIVE;
        this.completedAt = now;
    }

    /**
     * Retention (RF44): the text, the files (the bytes on disk go first) and the x-rays, which carry Pix keys, names and
     * links, go; the verdict, the signals and the detector runs stay for the history and the dashboard.
     */
    public void purgeContent(Instant now) {
        this.contentText = null;
        this.findings.clear();
        this.files.clear();
        this.purgedAt = now;
    }

    public boolean purged() {
        return purgedAt != null;
    }

    public boolean belongsTo(long user) {
        return userId == user;
    }

    public UUID id() {
        return id;
    }

    public long userId() {
        return userId;
    }

    public String ownerName() {
        return ownerName;
    }

    public AnalysisSource source() {
        return source;
    }

    public AnalysisStatus status() {
        return status;
    }

    public @Nullable String contentText() {
        return contentText;
    }

    public @Nullable Integer score() {
        return score;
    }

    public @Nullable Verdict verdict() {
        return verdict;
    }

    public @Nullable ScamType scamType() {
        return scamType;
    }

    public @Nullable String summary() {
        return summary;
    }

    public List<String> whatToDo() {
        return List.copyOf(whatToDo);
    }

    public boolean aiUsed() {
        return aiUsed;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public @Nullable Instant completedAt() {
        return completedAt;
    }

    public Instant purgeAt() {
        return purgeAt;
    }

    public @Nullable Instant purgedAt() {
        return purgedAt;
    }

    public List<AnalysisSignal> signals() {
        return List.copyOf(signals);
    }

    public List<AnalysisFinding> findings() {
        return List.copyOf(findings);
    }

    public List<DetectorRun> runs() {
        return List.copyOf(runs);
    }

    public List<AnalysisFile> files() {
        return List.copyOf(files);
    }
}
