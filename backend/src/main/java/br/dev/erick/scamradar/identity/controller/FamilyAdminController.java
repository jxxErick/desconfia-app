package br.dev.erick.scamradar.identity.controller;

import br.dev.erick.scamradar.identity.dto.CreatedInvite;
import br.dev.erick.scamradar.identity.dto.InviteRequest;
import br.dev.erick.scamradar.identity.dto.InviteResponse;
import br.dev.erick.scamradar.identity.dto.MemberResponse;
import br.dev.erick.scamradar.identity.dto.MemberUpdateRequest;
import br.dev.erick.scamradar.identity.service.InviteService;
import br.dev.erick.scamradar.identity.service.MemberService;
import br.dev.erick.scamradar.shared.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Members and invites, for guardians only (the route is guarded in the security configuration). */
@RestController
@RequestMapping("/api/admin")
class FamilyAdminController {

    private final MemberService members;
    private final InviteService invites;

    FamilyAdminController(MemberService members, InviteService invites) {
        this.members = members;
        this.invites = invites;
    }

    @GetMapping("/members")
    List<MemberResponse> members() {
        return members.members();
    }

    @PatchMapping("/members/{id}")
    MemberResponse update(@PathVariable long id, @RequestBody MemberUpdateRequest body) {
        return members.update(id, body);
    }

    @DeleteMapping("/members/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deactivate(CurrentUser guardian, @PathVariable long id) {
        members.deactivate(guardian, id);
    }

    @PostMapping("/invites")
    @ResponseStatus(HttpStatus.CREATED)
    CreatedInvite invite(CurrentUser guardian, @Valid @RequestBody InviteRequest body) {
        return invites.create(guardian, body);
    }

    @GetMapping("/invites")
    List<InviteResponse> pendingInvites() {
        return invites.pending();
    }

    @DeleteMapping("/invites/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revoke(@PathVariable long id) {
        invites.revoke(id);
    }
}
