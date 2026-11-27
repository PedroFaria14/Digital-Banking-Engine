package com.finora.banking.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finora.banking.adapter.in.web.controller.AuthController;
import com.finora.banking.adapter.in.web.exception.ErrorResponses;
import com.finora.banking.application.port.in.LoginUseCase;
import com.finora.banking.application.port.in.RegisterUserUseCase;
import com.finora.banking.infrastructure.config.WebConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.CannotCreateTransactionException;

@WebMvcTest(AuthController.class)
@Import({SecurityConfiguration.class, JwtConfiguration.class, WebConfiguration.class, ErrorResponses.class})
class ApiErrorsTest {

    private static final String BODY = """
            {"name":"Ana","email":"ana@example.com","password":"correct horse battery!"}
            """;
    @Autowired private MockMvc mvc;
    @MockitoBean private RegisterUserUseCase registration;
    @MockitoBean private LoginUseCase login;

    @Test
    void classifiesDatabaseUnavailabilityWithoutLeakingTheExceptionMessage() throws Exception {
        when(registration.register(any())).thenThrow(new CannotCreateTransactionException("password=should-not-leak"));
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("DATABASE_UNAVAILABLE"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("should-not-leak", "CannotCreateTransactionException", "stackTrace");
    }

    @Test
    void doesNotMisclassifyUnexpectedProgrammingErrorsAsBadInput() throws Exception {
        when(registration.register(any())).thenThrow(new IllegalArgumentException("sensitive-internal-detail"));
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isInternalServerError()).andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("sensitive-internal-detail", "IllegalArgumentException");
    }

    @Test
    void returnsNotAcceptableForAnUnsupportedResponseFormat() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_XML).content(BODY))
                .andExpect(status().isNotAcceptable()).andExpect(jsonPath("$.code").value("HTTP_NOT_ACCEPTABLE"));
    }
}
