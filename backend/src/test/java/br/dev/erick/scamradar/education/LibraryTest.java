package br.dev.erick.scamradar.education;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.testing.FamilySessions;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/** The scam library (T7.1): every family member reads it, nobody else. */
@IntegrationTest
@AutoConfigureMockMvc
class LibraryTest {

    @Autowired
    MockMvc mvc;

    @Test
    void theFamilyReadsTheTwelveScamsInTheCatalogOrder() throws Exception {
        var family = new FamilySessions(mvc);
        MockHttpSession mom = family.protectedMember(family.guardian(), "Mãe", "mae");

        mvc.perform(get("/api/library/scam-types").session(mom))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12))
                .andExpect(jsonPath("$[0].code").value("FAKE_RELATIVE"))
                .andExpect(jsonPath("$[0].title").value("Golpe do falso parente"))
                .andExpect(jsonPath("$[0].howItWorks").isNotEmpty())
                .andExpect(jsonPath("$[0].signs.length()").value(Matchers.greaterThan(0)))
                .andExpect(jsonPath("$[0].whatToDo[0]").value("Não faça o Pix agora."))
                .andExpect(jsonPath("$[11].code").value("FAKE_LOAN"))
                .andExpect(jsonPath("$[?(@.code == 'GENERIC')]").isEmpty());
    }

    @Test
    void nobodyReadsItWithoutSigningIn() throws Exception {
        mvc.perform(get("/api/library/scam-types")).andExpect(status().isUnauthorized());
    }
}
