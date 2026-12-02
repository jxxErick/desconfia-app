package br.dev.erick.scamradar.identity.controller;

import br.dev.erick.scamradar.identity.dto.MemberResponse;
import br.dev.erick.scamradar.identity.dto.PreferencesRequest;
import br.dev.erick.scamradar.identity.service.MemberService;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Each member's own settings: letter size, contrast and e-mail notices. */
@RestController
class PreferencesController {

    private final MemberService members;

    PreferencesController(MemberService members) {
        this.members = members;
    }

    @PutMapping("/api/me/preferences")
    MemberResponse change(CurrentUser user, @Valid @RequestBody PreferencesRequest body) {
        return members.changePreferences(user, body);
    }
}
