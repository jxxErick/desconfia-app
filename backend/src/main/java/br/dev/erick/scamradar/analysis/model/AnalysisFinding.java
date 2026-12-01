package br.dev.erick.scamradar.analysis.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

/** A structured x-ray (boleto, Pix, link) kept as JSON: each module brings its own shape. */
@Entity
@Table(name = "analysis_finding")
public class AnalysisFinding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_id")
    private Analysis analysis;

    @Column(nullable = false)
    private String kind;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String payload;

    protected AnalysisFinding() {}

    AnalysisFinding(Analysis analysis, String kind, String payloadJson) {
        this.analysis = analysis;
        this.kind = kind;
        this.payload = payloadJson;
    }

    public String kind() {
        return kind;
    }

    public String payload() {
        return payload;
    }
}
