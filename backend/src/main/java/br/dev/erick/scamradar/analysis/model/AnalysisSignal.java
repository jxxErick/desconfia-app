package br.dev.erick.scamradar.analysis.model;

import br.dev.erick.scamradar.analysis.spi.ScamType;
import br.dev.erick.scamradar.analysis.spi.Severity;
import br.dev.erick.scamradar.analysis.spi.Signal;
import br.dev.erick.scamradar.analysis.spi.Span;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.jspecify.annotations.Nullable;

@Entity
@Table(name = "analysis_signal")
public class AnalysisSignal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_id")
    private Analysis analysis;

    @Column(name = "detector_id", nullable = false)
    private String detectorId;

    @Column(nullable = false)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Severity severity;

    @Column(nullable = false)
    private double confidence;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String why;

    @Column(name = "span_start")
    private @Nullable Integer spanStart;

    @Column(name = "span_end")
    private @Nullable Integer spanEnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "scam_type", nullable = false)
    private ScamType scamType;

    private @Nullable String subject;

    protected AnalysisSignal() {}

    AnalysisSignal(Analysis analysis, String detectorId, Signal signal) {
        this.analysis = analysis;
        this.detectorId = detectorId;
        this.code = signal.code();
        this.severity = signal.severity();
        this.confidence = signal.confidence();
        this.title = signal.title();
        this.why = signal.why();
        Span span = signal.span();
        this.spanStart = span == null ? null : span.start();
        this.spanEnd = span == null ? null : span.end();
        this.scamType = signal.scamType();
        this.subject = signal.subject();
    }

    public String detectorId() {
        return detectorId;
    }

    public Signal toSignal() {
        Span span = spanStart != null && spanEnd != null ? new Span(spanStart, spanEnd) : null;
        return new Signal(code, severity, confidence, title, why, span, scamType, subject);
    }
}
