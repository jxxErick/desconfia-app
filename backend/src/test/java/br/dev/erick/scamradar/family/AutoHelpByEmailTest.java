package br.dev.erick.scamradar.family;

import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.testing.FamilySessions;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.mail.internet.MimeMessage;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The whole family loop committed for real, with e-mail on a local SMTP server (GreenMail; no real mailbox): a
 * suspicious result asks the guardian on its own, and the answer goes back to the member (RF32-RF34, RNF07).
 */
@IntegrationTest
@AutoConfigureMockMvc
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AutoHelpByEmailTest {

    @RegisterExtension
    static final GreenMailExtension SMTP = new GreenMailExtension(ServerSetupTest.SMTP.dynamicPort())
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication())
            .withPerMethodLifecycle(false);

    @DynamicPropertySource
    static void mail(DynamicPropertyRegistry registry) {
        registry.add("scamradar.notification.email-enabled", () -> "true");
        registry.add("spring.mail.host", () -> "127.0.0.1");
        registry.add("spring.mail.port", () -> SMTP.getSmtp().getPort());
        registry.add("spring.mail.properties.mail.smtp.auth", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.enable", () -> "false");
        registry.add("scamradar.site.public-url", () -> "https://desconfia.example");
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() throws Exception {
        await().atMost(Duration.ofSeconds(10))
                .until(() -> jdbc.queryForObject("SELECT count(*) FROM event_publication", Long.class) == 0);
        jdbc.update("DELETE FROM help_request");
        jdbc.update("DELETE FROM analysis");
        jdbc.update("DELETE FROM invite");
        jdbc.update("UPDATE app_user SET guardian_id = NULL");
        jdbc.update("DELETE FROM app_user");
        SMTP.purgeEmailFromAllMailboxes();
    }

    @Test
    void aSuspiciousResultAsksTheGuardianAndTheAnswerComesBack() throws Exception {
        var family = new FamilySessions(mvc);
        MockHttpSession guardian = family.guardian();
        MockHttpSession mom = family.protectedMember(guardian, "Mãe", "mae");
        mvc.perform(put("/api/me/preferences")
                        .with(xsrf())
                        .session(mom)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"largeText": true, "highContrast": false, "notifyByEmail": true,
                                 "email": "mae@example.com"}
                                """))
                .andExpect(status().isOk());

        mvc.perform(post("/api/analyses")
                        .with(xsrf())
                        .session(mom)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text": "Oi mãe, troquei de número 🙏 salva esse. Tô precisando pagar um boleto urgente hoje, consegue fazer um Pix pra mim?"}
                                """))
                .andExpect(status().isAccepted());

        MimeMessage toGuardian = awaitMail(1).getFirst();
        assertThat(toGuardian.getAllRecipients()[0]).hasToString("guardiao@example.com");
        assertThat(toGuardian.getSubject()).isEqualTo("Desconfia: Mãe pediu ajuda");
        assertThat(toGuardian.getContent().toString())
                .contains("O pedido foi automático")
                .contains("Golpe provável")
                .contains("https://desconfia.example/ajuda")
                .doesNotContain("troquei de número");

        String inbox = mvc.perform(get("/api/help-requests?status=OPEN").session(guardian))
                .andReturn()
                .getResponse()
                .getContentAsString();
        int request = JsonPath.read(inbox, "$[0].id");
        mvc.perform(post("/api/help-requests/" + request + "/answer")
                        .with(xsrf())
                        .session(guardian)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answer\": \"SCAM\", \"note\": \"Não faça o Pix, eu te ligo.\"}"))
                .andExpect(status().isOk());

        MimeMessage toMom = awaitMail(2).get(1);
        assertThat(toMom.getAllRecipients()[0]).hasToString("mae@example.com");
        assertThat(toMom.getSubject()).isEqualTo("Desconfia: Erick respondeu");
        assertThat(toMom.getContent().toString())
                .contains("É golpe")
                .contains("Não faça o Pix, eu te ligo.")
                .contains("https://desconfia.example/respostas");
    }

    @Test
    void aGuardiansOwnAnalysisAsksNobody() throws Exception {
        MockHttpSession guardian = new FamilySessions(mvc).guardian();

        mvc.perform(post("/api/analyses")
                        .with(xsrf())
                        .session(guardian)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"Me passa o código de 6 dígitos que chegou aí, é urgente\"}"))
                .andExpect(status().isAccepted());

        await().pollDelay(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(5)).until(() -> true);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM help_request", Long.class))
                .isZero();
        assertThat(SMTP.getReceivedMessages()).isEmpty();
    }

    private static List<MimeMessage> awaitMail(int count) {
        await().atMost(Duration.ofSeconds(20)).until(() -> SMTP.getReceivedMessages().length >= count);
        return List.of(SMTP.getReceivedMessages());
    }
}
