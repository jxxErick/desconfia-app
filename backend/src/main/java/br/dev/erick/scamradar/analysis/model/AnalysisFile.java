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
import org.jspecify.annotations.Nullable;

/** A print, photo or PDF sent with the analysis; the bytes are on the files volume, at {@link #path()}. */
@Entity
@Table(name = "analysis_file")
public class AnalysisFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_id")
    private Analysis analysis;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private String name;

    @Column(name = "media_type", nullable = false)
    private String mediaType;

    @Column(name = "size_bytes", nullable = false)
    private long size;

    @Column(nullable = false)
    private String sha256;

    @Column(nullable = false)
    private String path;

    protected AnalysisFile() {}

    AnalysisFile(Analysis analysis, int position, String name, FileType type, long size, String sha256, String path) {
        this.analysis = analysis;
        this.position = position;
        this.name = name;
        this.mediaType = type.mediaType();
        this.size = size;
        this.sha256 = sha256;
        this.path = path;
    }

    public long id() {
        if (id == null) {
            throw new IllegalStateException("file not saved yet");
        }
        return id;
    }

    public int position() {
        return position;
    }

    public String name() {
        return name;
    }

    public String mediaType() {
        return mediaType;
    }

    public long size() {
        return size;
    }

    public String sha256() {
        return sha256;
    }

    public String path() {
        return path;
    }
}
