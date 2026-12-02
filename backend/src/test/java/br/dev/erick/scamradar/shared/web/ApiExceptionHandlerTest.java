package br.dev.erick.scamradar.shared.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.dev.erick.scamradar.shared.exception.BusinessException;
import br.dev.erick.scamradar.shared.exception.NotFoundException;
import br.dev.erick.scamradar.shared.exception.TooManyRequestsException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class ApiExceptionHandlerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void businessErrorsBecome422WithAStableType() throws Exception {
        mvc.perform(get("/boom/business"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.type").value("urn:desconfia:problem:business-rule"))
                .andExpect(jsonPath("$.title").value("Não foi possível concluir"))
                .andExpect(jsonPath("$.detail").value("regra"));
    }

    @Test
    void notFoundBecomes404() throws Exception {
        mvc.perform(get("/boom/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Não encontramos a análise."));
    }

    @Test
    void rateLimitSendsRetryAfter() throws Exception {
        mvc.perform(get("/boom/limit"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"));
    }

    @Test
    void validationListsTheFields() throws Exception {
        mvc.perform(post("/boom/form").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").value("Informe o nome"));
    }

    @Test
    void unreadableBodiesBecome400() throws Exception {
        mvc.perform(post("/boom/form").contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:desconfia:problem:unreadable"));
    }

    @Test
    void unexpectedErrorsHideTheDetails() throws Exception {
        mvc.perform(get("/boom/crash"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Algo deu errado no servidor. Tente de novo em instantes."));
    }

    record Form(@NotBlank(message = "Informe o nome") String name) {}

    @RestController
    static class ThrowingController {

        @GetMapping("/boom/{kind}")
        String boom(@PathVariable String kind) {
            switch (kind) {
                case "business" -> throw new BusinessException("regra");
                case "missing" -> throw NotFoundException.of("a análise");
                case "limit" -> throw new TooManyRequestsException("calma", 60);
                default -> throw new IllegalStateException("secret internals");
            }
        }

        @PostMapping("/boom/form")
        String form(@Valid @RequestBody Form form) {
            return form.name();
        }
    }
}
