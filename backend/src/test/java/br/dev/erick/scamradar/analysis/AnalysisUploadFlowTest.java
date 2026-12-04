package br.dev.erick.scamradar.analysis;

import static br.dev.erick.scamradar.payment.model.BoletoBuilder.aBoleto;
import static br.dev.erick.scamradar.payment.model.PixCodeBuilder.aPixCode;
import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.testing.FamilySessions;
import br.dev.erick.scamradar.testing.TestFiles;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Prints, photos and PDFs through the API: checked by their bytes, analyzed and shown only to the family (RF02). */
@IntegrationTest
@AutoConfigureMockMvc
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AnalysisUploadFlowTest {

    private static final String CONVERSATION = "Oi mae, troquei de numero, salva esse.\n"
            + "Preciso pagar um boleto urgente hoje, consegue fazer um Pix pra mim?";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Value("${scamradar.files.dir}")
    Path filesDir;

    private MockHttpSession guardian;
    private MockHttpSession mom;
    private MockHttpSession uncle;

    @BeforeEach
    void signIn() throws Exception {
        var family = new FamilySessions(mvc);
        guardian = family.guardian();
        mom = family.protectedMember(guardian, "Mãe", "mae");
        uncle = family.protectedMember(guardian, "Tio", "tio");
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM help_request");
        jdbc.update("DELETE FROM analysis");
        jdbc.update("DELETE FROM invite");
        jdbc.update("UPDATE app_user SET guardian_id = NULL");
        jdbc.update("DELETE FROM app_user");
    }

    @Test
    void analyzesTheTextOfAPdfAndKeepsTheFileForTheResult() throws Exception {
        byte[] pdf = TestFiles.pdf(CONVERSATION);

        String id = upload(mom, null, file("conversa.pdf", "application/pdf", pdf));
        String result = awaitDone(mom, id);

        assertThat(JsonPath.<String>read(result, "$.verdict")).isEqualTo("LIKELY_SCAM");
        assertThat(JsonPath.<String>read(result, "$.source")).isEqualTo("UPLOAD");
        assertThat(JsonPath.<String>read(result, "$.text")).contains("troquei de numero");
        assertThat(JsonPath.<String>read(result, "$.files[0].name")).isEqualTo("conversa.pdf");
        assertThat(JsonPath.<String>read(result, "$.files[0].mediaType")).isEqualTo("application/pdf");
        assertThat(JsonPath.<Integer>read(result, "$.files[0].size")).isEqualTo(pdf.length);

        int fileId = JsonPath.read(result, "$.files[0].id");
        mvc.perform(get("/api/analyses/{id}/files/{fileId}", id, fileId).session(mom))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(content().bytes(pdf))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Content-Disposition", startsWith("inline; filename=\"conversa.pdf\"")));
    }

    @Test
    void joinsTheTypedMessageWithTheFiles() throws Exception {
        String id = upload(
                mom,
                "olha isso que chegou",
                file("print.png", "image/png", TestFiles.png(TestFiles.blank(40, 40))),
                file("conversa.pdf", "application/pdf", TestFiles.pdf(CONVERSATION)));
        String result = awaitDone(mom, id);

        assertThat(JsonPath.<String>read(result, "$.text")).startsWith("olha isso que chegou");
        assertThat(JsonPath.<List<String>>read(result, "$.files[*].name")).containsExactly("print.png", "conversa.pdf");
    }

    @Test
    void showsWhoGetsThePixOfAQrCodePrint() throws Exception {
        String pix = aPixCode()
                .key("52998224725")
                .receiver("MARIA GOLPE", "SAO PAULO")
                .amount("150.00")
                .build();

        String id = upload(mom, null, file("print.png", "image/png", TestFiles.png(TestFiles.qrCode(pix, 400))));
        String result = awaitDone(mom, id);

        assertThat(JsonPath.<List<String>>read(result, "$.findings[?(@.kind == 'PIX')].payload.receiverName"))
                .containsExactly("MARIA GOLPE");
    }

    @Test
    void readsTheBoletoFromTheBarsOfAPdf() throws Exception {
        String barcode = aBoleto().amount("189.90").barcode().digits();
        byte[] pdf = TestFiles.pdfWithImage("Boleto de cobrança", TestFiles.boletoBars(barcode), 400);

        String id = upload(mom, null, file("boleto.pdf", "application/pdf", pdf));
        String result = awaitDone(mom, id);

        assertThat(JsonPath.<List<String>>read(result, "$.findings[?(@.kind == 'BOLETO')].payload.barcode"))
                .containsExactly(barcode);
        assertThat(JsonPath.<List<String>>read(result, "$.findings[?(@.kind == 'BOLETO')].payload.source"))
                .containsExactly("BARCODE");
    }

    @Test
    void aBoletoPdfWithAnEditedLineIsCritical() throws Exception {
        String editedLine = aBoleto().bank("237").amount("1500.00").build().digits();
        String originalBars = aBoleto().amount("150.00").barcode().digits();
        byte[] pdf = TestFiles.pdfWithImage("Linha digitável: " + editedLine, TestFiles.boletoBars(originalBars), 400);

        String id = upload(mom, null, file("boleto.pdf", "application/pdf", pdf));
        String result = awaitDone(mom, id);

        assertThat(JsonPath.<String>read(result, "$.verdict")).isEqualTo("LIKELY_SCAM");
        assertThat(JsonPath.<List<String>>read(result, "$.signals[?(@.code == 'BOLETO_BARCODE_MISMATCH')].severity"))
                .containsExactly("CRITICAL");
    }

    @Test
    void theFileIsSeenByItsOwnerAndTheGuardianOnly() throws Exception {
        String id = upload(mom, null, file("conversa.pdf", "application/pdf", TestFiles.pdf(CONVERSATION)));
        int fileId = JsonPath.read(awaitDone(mom, id), "$.files[0].id");

        mvc.perform(get("/api/analyses/{id}/files/{fileId}", id, fileId).session(guardian))
                .andExpect(status().isOk());
        mvc.perform(get("/api/analyses/{id}/files/{fileId}", id, fileId).session(uncle))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/analyses/{id}/files/{fileId}", id, fileId + 1000).session(mom))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/analyses/{id}/files/{fileId}", id, fileId)).andExpect(status().isUnauthorized());
    }

    @Test
    void deletingTheAnalysisDeletesItsFiles() throws Exception {
        String id = upload(mom, null, file("conversa.pdf", "application/pdf", TestFiles.pdf(CONVERSATION)));
        awaitDone(mom, id);
        assertThat(Files.isDirectory(filesDir.resolve("analyses").resolve(id))).isTrue();

        mvc.perform(delete("/api/analyses/{id}", id).with(xsrf()).session(mom)).andExpect(status().isNoContent());

        assertThat(Files.exists(filesDir.resolve("analyses").resolve(id))).isFalse();
    }

    @Test
    void refusesWhatIsNotAPrintPhotoOrPdf() throws Exception {
        mvc.perform(request(mom, null, file("foto.jpg", "image/jpeg", "<svg/>".getBytes(StandardCharsets.UTF_8))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("\"foto.jpg\" não é")));
    }

    @Test
    void refusesALongPdfAndAnEmptySubmission() throws Exception {
        byte[] sixPages = TestFiles.pdf("1", "2", "3", "4", "5", "6");

        mvc.perform(request(mom, null, file("extrato.pdf", "application/pdf", sixPages)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("6 páginas")));
        mvc.perform(request(mom, "   "))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail")
                        .value("Cole uma mensagem ou escolha um print, uma foto ou um PDF para analisar."));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM analysis", Long.class))
                .isZero();
    }

    private static MockMultipartFile file(String name, String type, byte[] bytes) {
        return new MockMultipartFile("files", name, type, bytes);
    }

    private static MockMultipartHttpServletRequestBuilder request(
            MockHttpSession session, String text, MockMultipartFile... files) {
        MockMultipartHttpServletRequestBuilder request = multipart("/api/analyses");
        for (MockMultipartFile file : files) {
            request.file(file);
        }
        if (text != null) {
            request.param("text", text);
        }
        request.with(xsrf()).session(session);
        return request;
    }

    private String upload(MockHttpSession session, String text, MockMultipartFile... files) throws Exception {
        String body = mvc.perform(request(session, text, files))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String awaitDone(MockHttpSession session, String id) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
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
}
