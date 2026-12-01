package br.dev.erick.scamradar.analysis;

import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The whole pipeline through the API, committed for real: the analysis runs on another thread (RF07, RF13, RF14). */
@IntegrationTest
@AutoConfigureMockMvc
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AnalysisFlowTest {

    private static final String FAKE_RELATIVE = "Oi mãe, troquei de número 🙏 salva esse. Tô precisando pagar um boleto"
            + " urgente hoje, consegue fazer um Pix pra mim?";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    private MockHttpSession session;

    @BeforeEach
    void signIn() throws Exception {
        session = (MockHttpSession) mvc.perform(post("/api/auth/setup")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Erick", "username": "erick", "password": "senha-forte-1",
                                 "confirmation": "senha-forte-1"}
                                """))
                .andExpect(status().isCreated())
                .andReturn()
                .getRequest()
                .getSession();
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM analysis");
        jdbc.update("DELETE FROM app_user");
    }

    @Test
    void flagsTheFakeRelativeScamWithHighlightsAndAdvice() throws Exception {
        String id = create(FAKE_RELATIVE);

        String result = awaitDone(id);

        assertThat(JsonPath.<String>read(result, "$.verdict")).isEqualTo("LIKELY_SCAM");
        assertThat(JsonPath.<String>read(result, "$.verdictLabel")).isEqualTo("Golpe provável");
        assertThat(JsonPath.<Integer>read(result, "$.score")).isGreaterThanOrEqualTo(85);
        assertThat(JsonPath.<String>read(result, "$.scamType")).isEqualTo("FAKE_RELATIVE");
        assertThat(JsonPath.<List<String>>read(result, "$.signals[*].code"))
                .contains("MSG_NEW_NUMBER", "MSG_PAYMENT_REQUEST", "MSG_URGENCY", "FAKE_RELATIVE_MONEY");
        assertThat(JsonPath.<List<String>>read(result, "$.whatToDo"))
                .contains("Ligue para o número antigo da pessoa ou para alguém da família.");
        assertThat(JsonPath.<String>read(result, "$.text")).isEqualTo(FAKE_RELATIVE);

        List<Integer> starts = JsonPath.read(result, "$.signals[?(@.code == 'MSG_NEW_NUMBER')].start");
        List<Integer> ends = JsonPath.read(result, "$.signals[?(@.code == 'MSG_NEW_NUMBER')].end");
        assertThat(FAKE_RELATIVE.substring(starts.getFirst(), ends.getFirst())).isEqualTo("troquei de número");
    }

    @Test
    void findsNoSignsInAnOrdinaryMessageButNeverSaysSafe() throws Exception {
        String result = awaitDone(create("Oi mãe, chego aí no domingo pro almoço, quer que eu leve alguma coisa?"));

        assertThat(JsonPath.<String>read(result, "$.verdict")).isEqualTo("NO_SIGNS");
        assertThat(JsonPath.<String>read(result, "$.verdictLabel")).isEqualTo("Nenhum sinal de golpe encontrado");
        assertThat(JsonPath.<String>read(result, "$.summary")).contains("não garante que é seguro");
    }

    @Test
    void listsAndDeletesTheHistory() throws Exception {
        String id = create(FAKE_RELATIVE);
        awaitDone(id);

        mvc.perform(get("/api/analyses").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(id))
                .andExpect(jsonPath("$.items[0].verdictLabel").value("Golpe provável"))
                .andExpect(jsonPath("$.items[0].ownerName").value("Erick"));

        mvc.perform(delete("/api/analyses/{id}", id).with(xsrf()).session(session))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/analyses/{id}", id).session(session)).andExpect(status().isNotFound());
    }

    @Test
    void streamsTheResult() throws Exception {
        String id = create(FAKE_RELATIVE);
        awaitDone(id);

        var stream = mvc.perform(get("/api/analyses/{id}/events", id).session(session))
                .andExpect(request().asyncStarted())
                .andReturn();
        String body =
                mvc.perform(asyncDispatch(stream)).andReturn().getResponse().getContentAsString();

        assertThat(body).contains("event:snapshot").contains("event:done").contains("LIKELY_SCAM");
    }

    @Test
    void refusesEmptyText() throws Exception {
        mvc.perform(post("/api/analyses")
                        .with(xsrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.text").value("Cole ou compartilhe o que você quer analisar"));
    }

    @Test
    void needsLogin() throws Exception {
        mvc.perform(get("/api/analyses")).andExpect(status().isUnauthorized());
    }

    private String create(String text) throws Exception {
        String body = mvc.perform(post("/api/analyses")
                        .with(xsrf())
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": " + quote(text) + "}"))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String awaitDone(String id) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (System.nanoTime() < deadline) {
            String body = mvc.perform(get("/api/analyses/{id}", id).session(session))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            if (!"RUNNING".equals(JsonPath.read(body, "$.status"))) {
                return body;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("analysis did not finish in time");
    }

    private static String quote(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
