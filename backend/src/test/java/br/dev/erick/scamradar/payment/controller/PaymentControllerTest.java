package br.dev.erick.scamradar.payment.controller;

import static br.dev.erick.scamradar.testing.Xsrf.xsrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.payment.model.PixCodeBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@AutoConfigureMockMvc
@WithMockUser(roles = "PROTECTED")
class PaymentControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void inspectsABoleto() throws Exception {
        mvc.perform(post("/api/payment/boleto/inspect")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"10491.44338 55119.000002 00000.000141 1 25230000093423\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slipKind").value("BANK_SLIP"))
                .andExpect(jsonPath("$.bankCode").value("104"))
                .andExpect(jsonPath("$.bankName").value("CAIXA ECONOMICA FEDERAL"))
                .andExpect(jsonPath("$.amount").value(934.23))
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.segments.length()").value(11));
    }

    @Test
    void inspectsAPixCode() throws Exception {
        String body = "{\"text\": \"" + PixCodeBuilder.BCB_EXAMPLE + "\"}";

        mvc.perform(post("/api/payment/pix/inspect")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiverName").value("Fulano de Tal"))
                .andExpect(jsonPath("$.crcValid").value(true))
                .andExpect(jsonPath("$.keyType").value("RANDOM"));
    }

    @Test
    void explainsWhatIsNotABoleto() throws Exception {
        mvc.perform(post("/api/payment/boleto/inspect")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"oi mae\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("47 números")));
    }

    @Test
    void requiresText() throws Exception {
        mvc.perform(post("/api/payment/pix/inspect")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.text").value("Cole a linha do boleto ou o Pix copia e cola"));
    }
}
