package br.dev.erick.scamradar.education.controller;

import br.dev.erick.scamradar.education.dto.ScamTypeResponse;
import br.dev.erick.scamradar.education.service.LibraryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class LibraryController {

    private final LibraryService library;

    LibraryController(LibraryService library) {
        this.library = library;
    }

    @GetMapping("/api/library/scam-types")
    List<ScamTypeResponse> scamTypes() {
        return library.scamTypes();
    }
}
