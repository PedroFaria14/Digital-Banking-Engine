package com.finora.banking.infrastructure.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import com.finora.banking.adapter.in.web.exception.ErrorResponses;
import com.finora.banking.infrastructure.config.WebConfiguration;
import com.finora.banking.infrastructure.config.DocumentationConfiguration;
import com.finora.banking.application.port.in.RegisterUserUseCase;
import com.finora.banking.application.port.in.LoginUseCase;
import com.finora.banking.application.port.in.GetCurrentUserUseCase;
import com.finora.banking.application.port.in.CreateAccountUseCase;
import com.finora.banking.application.port.in.GetAccountUseCase;
import com.finora.banking.application.port.in.ListAccountsUseCase;
import com.finora.banking.application.port.in.ProcessTransactionUseCase;
import com.finora.banking.application.port.in.GetStatementUseCase;
import com.finora.banking.application.port.in.ListNotificationsUseCase;
import com.finora.banking.application.port.in.MarkNotificationReadUseCase;

@WebMvcTest(
        properties = "finora.security.allowed-origin=http://localhost:4200",
        excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@Import({SecurityConfiguration.class, JwtConfiguration.class, WebConfiguration.class, DocumentationConfiguration.class, ErrorResponses.class})
class SecurityConfigurationTest {

    @MockitoBean private RegisterUserUseCase registration;
    @MockitoBean private LoginUseCase login;
    @MockitoBean private GetCurrentUserUseCase currentUser;
    @MockitoBean private CreateAccountUseCase creation;
    @MockitoBean private GetAccountUseCase account;
    @MockitoBean private ListAccountsUseCase listing;
    @MockitoBean private ProcessTransactionUseCase operations;
    @MockitoBean private GetStatementUseCase statements;
    @MockitoBean private ListNotificationsUseCase notifications;
    @MockitoBean private MarkNotificationReadUseCase reading;

    @Autowired
    private MockMvc mvc;

    @Test
    void servesDocumentationWithoutOpeningBusinessEndpoints() throws Exception {
        mvc.perform(get("/docs/index.html")).andExpect(status().isOk());
        mvc.perform(get("/docs/openapi.yaml")).andExpect(status().isOk());
        mvc.perform(get("/docs/assets/swagger-ui-bundle.js")).andExpect(status().isOk());
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(post("/docs/index.html")).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsAnonymousAccessToBusinessEndpoints() throws Exception {
        mvc.perform(get("/api/accounts"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    @Test
    @WithMockUser
    void deniesUnknownExportRoutesEvenForAnAuthenticatedPrincipal() throws Exception {
        mvc.perform(get("/api/accounts/1/transactions/export"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsAttemptsToMutateHealthEndpoints() throws Exception {
        mvc.perform(post("/actuator/health/readiness"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void doesNotExposeTheAggregateHealthEndpoint() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsPreflightOnlyFromTheConfiguredOrigin() throws Exception {
        mvc.perform(options("/api/accounts")
                        .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
    }

    @Test
    void rejectsPreflightFromAnUnknownOrigin() throws Exception {
        mvc.perform(options("/api/accounts")
                        .header(HttpHeaders.ORIGIN, "https://untrusted.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }
}
