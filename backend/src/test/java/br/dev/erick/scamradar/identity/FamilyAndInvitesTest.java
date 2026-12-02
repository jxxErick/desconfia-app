package br.dev.erick.scamradar.identity;

import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.identity.model.Invite;
import br.dev.erick.scamradar.identity.model.InviteToken;
import br.dev.erick.scamradar.identity.model.Role;
import br.dev.erick.scamradar.identity.repository.InviteRepository;
import br.dev.erick.scamradar.testing.FamilySessions;
import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@AutoConfigureMockMvc
class FamilyAndInvitesTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    InviteRepository invites;

    @Autowired
    Clock clock;

    private FamilySessions family;
    private MockHttpSession guardian;

    @BeforeEach
    void setUp() throws Exception {
        family = new FamilySessions(mvc);
        guardian = family.guardian();
    }

    @Test
    void anInviteLinkBringsMomIntoTheFamily() throws Exception {
        String token = family.invite(guardian, "Mãe", "PROTECTED");

        mvc.perform(get("/api/auth/invites/" + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mãe"))
                .andExpect(jsonPath("$.invitedBy").value("Erick"));

        MockHttpSession mom = family.accept(token, "mae");

        mvc.perform(get("/api/auth/me").session(mom))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mãe"))
                .andExpect(jsonPath("$.role").value("PROTECTED"))
                .andExpect(jsonPath("$.guardianName").value("Erick"))
                .andExpect(jsonPath("$.autoHelp").value(true));
    }

    @Test
    void aLinkWorksOnlyOnce() throws Exception {
        String token = family.invite(guardian, "Mãe", "PROTECTED");
        family.accept(token, "mae");

        mvc.perform(get("/api/auth/invites/" + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail")
                        .value("Este convite não vale mais. Peça um novo para quem convidou você."));
        mvc.perform(acceptRequest(token, "outra")).andExpect(status().isNotFound());
    }

    @Test
    void anOldLinkExpires() throws Exception {
        var token = InviteToken.generate();
        invites.save(Invite.create(
                token,
                "Tia",
                Role.PROTECTED,
                memberId(guardian),
                clock.instant().minus(Duration.ofDays(8)),
                Duration.ofDays(7)));

        mvc.perform(get("/api/auth/invites/" + token.value())).andExpect(status().isNotFound());
    }

    @Test
    void theDatabaseKeepsOnlyTheHashOfTheLink() throws Exception {
        String token = family.invite(guardian, "Mãe", "PROTECTED");

        assertThat(invites.findByTokenHash(token)).isEmpty();
        assertThat(invites.findByTokenHash(InviteToken.hashOf(token))).isPresent();
    }

    @Test
    void refusesAUsernameThatIsTaken() throws Exception {
        String token = family.invite(guardian, "Mãe", "PROTECTED");

        mvc.perform(acceptRequest(token, "ERICK"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Esse usuário já existe. Escolha outro."));
    }

    @Test
    void onlyGuardiansManageTheFamily() throws Exception {
        MockHttpSession mom = family.protectedMember(guardian, "Mãe", "mae");

        mvc.perform(get("/api/admin/members").session(mom)).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/invites")
                        .with(xsrf())
                        .session(mom)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Primo\", \"role\": \"GUARDIAN\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void theGuardianSeesMembersAndPendingInvites() throws Exception {
        family.protectedMember(guardian, "Mãe", "mae");
        family.invite(guardian, "Pai", "PROTECTED");

        mvc.perform(get("/api/admin/members").session(guardian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].name").value("Mãe"))
                .andExpect(jsonPath("$[1].guardianName").value("Erick"));
        mvc.perform(get("/api/admin/invites").session(guardian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Pai"))
                .andExpect(jsonPath("$[0].token").doesNotExist());
    }

    @Test
    void aRevokedInviteStopsWorking() throws Exception {
        String token = family.invite(guardian, "Pai", "PROTECTED");
        String pending = mvc.perform(get("/api/admin/invites").session(guardian))
                .andReturn()
                .getResponse()
                .getContentAsString();
        int id = JsonPath.read(pending, "$[0].id");

        mvc.perform(delete("/api/admin/invites/" + id).with(xsrf()).session(guardian))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/auth/invites/" + token)).andExpect(status().isNotFound());
    }

    @Test
    void theGuardianTurnsOffAutomaticHelp() throws Exception {
        long momId = memberId(family.protectedMember(guardian, "Mãe", "mae"));

        mvc.perform(patch("/api/admin/members/" + momId)
                        .with(xsrf())
                        .session(guardian)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"autoHelp\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autoHelp").value(false));
    }

    @Test
    void aRemovedMemberCanNoLongerSignIn() throws Exception {
        long momId = memberId(family.protectedMember(guardian, "Mãe", "mae"));

        mvc.perform(delete("/api/admin/members/" + momId).with(xsrf()).session(guardian))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"mae\", \"password\": \"" + FamilySessions.PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theGuardianCannotRemoveThemselves() throws Exception {
        mvc.perform(delete("/api/admin/members/" + memberId(guardian))
                        .with(xsrf())
                        .session(guardian))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void eachMemberSetsTheirOwnLettersAndNotices() throws Exception {
        MockHttpSession mom = family.protectedMember(guardian, "Mãe", "mae");

        mvc.perform(put("/api/me/preferences")
                        .with(xsrf())
                        .session(mom)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"largeText": true, "highContrast": true, "notifyByEmail": true, "email": ""}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.largeText").value(true))
                .andExpect(jsonPath("$.highContrast").value(true))
                .andExpect(jsonPath("$.notifyByEmail").value(false));

        mvc.perform(put("/api/me/preferences")
                        .with(xsrf())
                        .session(mom)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"largeText": true, "highContrast": false, "notifyByEmail": true,
                                 "email": "mae@example.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notifyByEmail").value(true))
                .andExpect(jsonPath("$.email").value("mae@example.com"));
    }

    private long memberId(MockHttpSession session) throws Exception {
        Number id = JsonPath.read(
                mvc.perform(get("/api/auth/me").session(session))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");
        return id.longValue();
    }

    private static org.springframework.test.web.servlet.RequestBuilder acceptRequest(String token, String username) {
        return post("/api/auth/invites/" + token)
                .with(xsrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "%s", "password": "%s", "confirmation": "%s"}
                        """.formatted(username, FamilySessions.PASSWORD, FamilySessions.PASSWORD));
    }
}
