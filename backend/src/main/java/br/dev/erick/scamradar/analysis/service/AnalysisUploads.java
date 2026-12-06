package br.dev.erick.scamradar.analysis.service;

import br.dev.erick.scamradar.analysis.config.AnalysisProperties;
import br.dev.erick.scamradar.analysis.dto.UploadedFile;
import br.dev.erick.scamradar.analysis.model.ContentHash;
import br.dev.erick.scamradar.analysis.model.FileType;
import br.dev.erick.scamradar.analysis.model.StoredFile;
import br.dev.erick.scamradar.analysis.spi.ContentExtractor;
import br.dev.erick.scamradar.analysis.spi.SubmittedFile;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import br.dev.erick.scamradar.shared.service.FileStorageService;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The prints, photos and PDFs of an analysis (RF02, RNF04): the type comes from the bytes, each extractor looks at its
 * own kind (pages of a PDF, size of an image) and the bytes go to the files volume under a generated name.
 */
@Component
public class AnalysisUploads {

    private static final Logger log = LoggerFactory.getLogger(AnalysisUploads.class);
    private static final int MAX_NAME = 120;
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}");
    private static final String FOLDER = "analyses/";

    private final List<ContentExtractor> extractors;
    private final FileStorageService storage;
    private final AnalysisProperties properties;

    public AnalysisUploads(
            List<ContentExtractor> extractors, FileStorageService storage, AnalysisProperties properties) {
        this.extractors = List.copyOf(extractors);
        this.storage = storage;
        this.properties = properties;
    }

    /** Refuses, with a pt-BR reason, anything the pipeline could not or should not read. */
    public List<SubmittedFile> check(List<UploadedFile> uploads) {
        if (uploads.size() > properties.maxFiles()) {
            throw new BusinessException("Mande no máximo " + properties.maxFiles() + " arquivos por vez.");
        }
        return uploads.stream().map(this::check).toList();
    }

    public List<StoredFile> store(UUID analysisId, List<SubmittedFile> files) {
        var stored = new ArrayList<StoredFile>();
        for (SubmittedFile file : files) {
            FileType type = FileType.ofMediaType(file.mediaType()).orElseThrow();
            byte[] bytes = file.bytes();
            String path = folderOf(analysisId) + (stored.size() + 1) + "." + type.extension();
            storage.write(path, bytes);
            stored.add(new StoredFile(file.name(), type, bytes.length, ContentHash.sha256(bytes), path));
        }
        return stored;
    }

    public byte[] read(String path) {
        return storage.read(path);
    }

    /**
     * Best effort: a folder left behind is only disk space, never a broken analysis. Says whether the files are gone
     * (retention tries again later when they are not).
     */
    public boolean discard(UUID analysisId) {
        try {
            storage.deleteTree(folderOf(analysisId));
            return true;
        } catch (UncheckedIOException e) {
            log.warn("Could not delete the files of analysis {}", analysisId);
            return false;
        }
    }

    private SubmittedFile check(UploadedFile upload) {
        String name = displayName(upload.name());
        byte[] bytes = upload.bytes();
        if (bytes.length == 0) {
            throw new BusinessException("O arquivo \"" + name + "\" está vazio.");
        }
        FileType type = FileType.sniff(bytes)
                .orElseThrow(() -> new BusinessException("O arquivo \"" + name
                        + "\" não é um print, uma foto nem um PDF. Mande uma imagem (JPG, PNG ou WebP) ou um PDF."));
        var file = new SubmittedFile(name, type.mediaType(), bytes);
        extractors.stream()
                .map(extractor -> extractor.problemWith(file))
                .flatMap(Optional::stream)
                .findFirst()
                .ifPresent(problem -> {
                    throw new BusinessException(problem);
                });
        return file;
    }

    /** "C:\fakepath\print.png" → "print.png": only shown back to the person, never used as a path. */
    static String displayName(String raw) {
        String name = raw.replace('\\', '/');
        name = CONTROL.matcher(name.substring(name.lastIndexOf('/') + 1))
                .replaceAll("")
                .strip();
        if (name.isEmpty()) {
            return "arquivo";
        }
        return name.length() <= MAX_NAME ? name : name.substring(0, MAX_NAME);
    }

    private static String folderOf(UUID analysisId) {
        return FOLDER + analysisId + "/";
    }
}
