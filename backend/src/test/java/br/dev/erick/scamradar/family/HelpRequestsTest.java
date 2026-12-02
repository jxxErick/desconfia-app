package br.dev.erick.scamradar.family;

import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.testing.FamilySessions;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;

/** "Perguntar pro guardião" and the one-tap answers, with who may see and do what (RF32, RF33). */
@IntegrationTest
@AutoConfigureMockMvc
class HelpRequestsTest {

    private static final String MESSAGE = "Oi mãe, troquei de número, salva esse. Consegue fazer um Pix pra mim?";

    @Autowired
    MockMvc mvc;

    private FamilySessions family;
    private MockHttpSession guardian;
    private MockHttpSession mom;

    @BeforeEach
    void setUp() throws Exception {
        family = new FamilySessions(mvc);
        guardian = family.guardian();
        mom = family.protectedMember(guardian, "Mãe", "mae");
    }

    @Test
    void momAsksAndTheGuardianAnswers() throws Exception {
        String analysis = analyze(mom, MESSAGE);
        mvc.perform(get("/api/analyses/" + analysis + "/help-request").session(mom))
                .andExpect(status().isNoContent());

        mvc.perform(ask(mom, analysis, "chegou agora, é verdade?"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.requesterName").value("Mãe"))
                .andExpect(jsonPath("$.automatic").value(false))
                .andExpect(jsonPath("$.note").value("chegou agora, é verdade?"));

        mvc.perform(get("/api/help-requests/open-count").session(guardian))
                .andExpect(jsonPath("$.open").value(1));
        String inbox = mvc.perform(get("/api/help-requests?status=OPEN").session(guardian))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].excerpt", startsWith("Oi mãe, troquei de número")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        int request = JsonPath.read(inbox, "$[0].id");

        mvc.perform(answer(guardian, request, "SCAM", "Não pague! Me liga."))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ANSWERED"))
                .andExpect(jsonPath("$.answerLabel").value("É golpe"))
                .andExpect(jsonPath("$.answeredByName").value("Erick"));

        mvc.perform(get("/api/help-requests").session(mom))
                .andExpect(jsonPath("$[0].answer").value("SCAM"))
                .andExpect(jsonPath("$[0].answerNote").value("Não pague! Me liga."));
        mvc.perform(get("/api/analyses/" + analysis + "/help-request").session(mom))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ANSWERED"));
        mvc.perform(get("/api/help-requests/open-count").session(guardian))
                .andExpect(jsonPath("$.open").value(0));
    }

    @Test
    void askingAgainKeepsOneRequestAndTheNewNote() throws Exception {
        String analysis = analyze(mom, MESSAGE);
        String first =
                mvc.perform(ask(mom, analysis, null)).andReturn().getResponse().getContentAsString();

        mvc.perform(ask(mom, analysis, "e agora?"))
                .andExpect(jsonPath("$.id").value(JsonPath.<Integer>read(first, "$.id")))
                .andExpect(jsonPath("$.note").value("e agora?"));
    }

    @Test
    void onlyGuardiansAnswer() throws Exception {
        String analysis = analyze(mom, MESSAGE);
        int request = JsonPath.read(
                mvc.perform(ask(mom, analysis, null)).andReturn().getResponse().getContentAsString(), "$.id");

        mvc.perform(answer(mom, request, "SAFE", null)).andExpect(status().isForbidden());
    }

    @Test
    void theGuardianDoesNotAskThemselves() throws Exception {
        String analysis = analyze(guardian, MESSAGE);

        mvc.perform(ask(guardian, analysis, null)).andExpect(status().isUnprocessableContent());
    }

    @Test
    void nobodyAsksAboutSomeoneElsesMessage() throws Exception {
        MockHttpSession dad = family.protectedMember(guardian, "Pai", "pai");
        String dadsAnalysis = analyze(dad, MESSAGE);

        mvc.perform(ask(mom, dadsAnalysis, null)).andExpect(status().isNotFound());
    }

    @Test
    void eachMemberSeesOnlyTheirOwnRequests() throws Exception {
        MockHttpSession dad = family.protectedMember(guardian, "Pai", "pai");
        mvc.perform(ask(mom, analyze(mom, MESSAGE), null)).andExpect(status().isCreated());

        mvc.perform(get("/api/help-requests").session(dad))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/help-requests").session(guardian))
                .andExpect(jsonPath("$.length()").value(1));
    }

    private String analyze(MockHttpSession who, String text) throws Exception {
        String created = mvc.perform(post("/api/analyses")
                        .with(xsrf())
                        .session(who)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"" + text + "\"}"))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(created, "$.id");
    }

    private static RequestBuilder ask(MockHttpSession who, String analysis, String note) {
        return post("/api/analyses/" + analysis + "/help-requests")
                .with(xsrf())
                .session(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content(note == null ? "{}" : "{\"note\": \"" + note + "\"}");
    }

    private static RequestBuilder answer(MockHttpSession who, int request, String answer, String note) {
        return post("/api/help-requests/" + request + "/answer")
                .with(xsrf())
                .session(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        note == null
                                ? "{\"answer\": \"" + answer + "\"}"
                                : "{\"answer\": \"" + answer + "\", \"note\": \"" + note + "\"}");
    }
}
