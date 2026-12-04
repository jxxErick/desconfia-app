package br.dev.erick.scamradar.analysis.controller;

import br.dev.erick.scamradar.analysis.dto.AnalysisCreated;
import br.dev.erick.scamradar.analysis.dto.AnalysisResponse;
import br.dev.erick.scamradar.analysis.dto.CreateAnalysisRequest;
import br.dev.erick.scamradar.analysis.dto.FileContent;
import br.dev.erick.scamradar.analysis.dto.HistoryPage;
import br.dev.erick.scamradar.analysis.dto.UploadedFile;
import br.dev.erick.scamradar.analysis.model.AnalysisSource;
import br.dev.erick.scamradar.analysis.service.AnalysisService;
import br.dev.erick.scamradar.shared.exception.BusinessException;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import jakarta.validation.Valid;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/analyses")
class AnalysisController {

    private final AnalysisService analyses;

    AnalysisController(AnalysisService analyses) {
        this.analyses = analyses;
    }

    /** 202: the analysis runs in the background; the result arrives at /events. */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<AnalysisCreated> create(CurrentUser user, @Valid @RequestBody CreateAnalysisRequest request) {
        return accepted(analyses.create(user, request, AnalysisSource.PASTE));
    }

    /** Prints, photos and PDFs, with or without a message (RF02). Same answer as the JSON version. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<AnalysisCreated> upload(
            CurrentUser user,
            @RequestParam(required = false) @Nullable String text,
            @RequestParam(name = "files", required = false) @Nullable List<MultipartFile> files) {
        List<UploadedFile> uploads = files == null
                ? List.of()
                : files.stream()
                        .filter(file -> !file.isEmpty())
                        .map(AnalysisController::toUpload)
                        .toList();
        return accepted(analyses.upload(user, text, uploads));
    }

    @GetMapping(path = "/{id}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter events(CurrentUser user, @PathVariable UUID id) {
        return analyses.follow(user, id);
    }

    @GetMapping("/{id}")
    AnalysisResponse get(CurrentUser user, @PathVariable UUID id) {
        return analyses.get(user, id);
    }

    /** The file as it was sent, typed by its bytes; never cached, it may be a family member's message. */
    @GetMapping("/{id}/files/{fileId}")
    ResponseEntity<byte[]> file(CurrentUser user, @PathVariable UUID id, @PathVariable long fileId) {
        FileContent file = analyses.file(user, id, fileId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mediaType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline()
                                .filename(file.name(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .cacheControl(CacheControl.noStore())
                .body(file.bytes());
    }

    @GetMapping
    HistoryPage history(
            CurrentUser user,
            @RequestParam(required = false) @Nullable Instant before,
            @RequestParam(defaultValue = "20") int size) {
        return analyses.history(user, before, size);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(CurrentUser user, @PathVariable UUID id) {
        analyses.delete(user, id);
    }

    private static ResponseEntity<AnalysisCreated> accepted(AnalysisCreated created) {
        return ResponseEntity.accepted()
                .location(URI.create("/api/analyses/" + created.id()))
                .body(created);
    }

    private static UploadedFile toUpload(MultipartFile file) {
        try {
            return new UploadedFile(Objects.requireNonNullElse(file.getOriginalFilename(), ""), file.getBytes());
        } catch (IOException e) {
            throw new BusinessException("Não deu para receber o arquivo. Tente mandar de novo.");
        }
    }
}
