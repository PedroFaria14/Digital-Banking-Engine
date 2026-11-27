package com.finora.banking.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AuthenticationIT {

    private static final String PASSWORD = "correct horse battery!";
    private static final AtomicInteger CLIENT_SEQUENCE = new AtomicInteger();

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17.11-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwords;
    @Autowired private JwtDecoder decoder;
    @Autowired private JwtEncoder encoder;
    private String clientAddress;

    @BeforeEach
    void isolateDisposableDataAndRateLimitClient() {
        jdbc.execute("TRUNCATE banking.notifications, banking.transactions, banking.accounts, banking.users RESTART IDENTITY CASCADE");
        clientAddress = "192.0.2." + CLIENT_SEQUENCE.incrementAndGet();
    }

    @Test
    void registersWithBcryptAndDoesNotReturnCredentials() throws Exception {
        var response = registration(" ANA@EXAMPLE.COM ")
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/users/me"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andExpect(jsonPath("$.email").value("ana@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist()).andReturn();
        assertThat(mapper.readTree(response.getResponse().getContentAsString()).size()).isEqualTo(5);
        String storedHash = jdbc.queryForObject("SELECT password_hash FROM banking.users", String.class);
        assertThat(storedHash).startsWith("$2a$12$").isNotEqualTo(PASSWORD);
        assertThat(passwords.matches(PASSWORD, storedHash)).isTrue();
    }

    @Test
    void logsInAndReturnsOnlyTheAuthenticatedProfileEvenWithAnotherUserParameter() throws Exception {
        registration("ana@example.com").andExpect(status().isCreated());
        registration("bia@example.com").andExpect(status().isCreated());
        String token = loginToken("ana@example.com");
        var jwt = decoder.decode(token);
        assertThat(jwt.getSubject()).isEqualTo("1");
        assertThat(jwt.getClaims()).doesNotContainKeys("email", "passwordHash", "password");
        mvc.perform(get("/api/users/me").param("userId", "2").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("ana@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(get("/api/accounts/1/transactions/export").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void rejectsNormalizedDuplicateEmailWithACataloguedConflict() throws Exception {
        registration("ana@example.com").andExpect(status().isCreated());
        registration("ANA@EXAMPLE.COM").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_EMAIL_ALREADY_EXISTS"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM banking.users", Integer.class)).isEqualTo(1);
    }

    @Test
    void concurrentRegistrationsNeverCreateDuplicateUsers() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> registerAfterSignal(start));
            var second = executor.submit(() -> registerAfterSignal(start));
            start.countDown();
            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM banking.users", Integer.class)).isEqualTo(1);
    }

    @Test
    void doesNotDistinguishUnknownEmailFromWrongPassword() throws Exception {
        registration("ana@example.com").andExpect(status().isCreated());
        String known = request("/api/auth/login", Map.of("email", "ana@example.com", "password", "incorrect password!"))
                .andExpect(status().isUnauthorized()).andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andReturn().getResponse().getContentAsString();
        String unknown = request("/api/auth/login", Map.of("email", "unknown@example.com", "password", "incorrect password!"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertThat(known).isEqualTo(unknown).contains("AUTH_INVALID_CREDENTIALS").doesNotContain(PASSWORD);
    }

    @Test
    void rejectsMissingMalformedAndExpiredTokensThroughTheRealResourceServer() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-token"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_INVALID_TOKEN"));
        Instant now = Instant.now();
        String expired = sign("1", now.minusSeconds(1800), now.minusSeconds(900));
        mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_INVALID_TOKEN"));
        String invalidSubject = sign("-1", now.minusSeconds(1), now.plusSeconds(899));
        mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + invalidSubject))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_INVALID_TOKEN"));
    }

    @Test
    void doesNotAcceptQueryStringTokensOrAuthenticationCookies() throws Exception {
        registration("ana@example.com").andExpect(status().isCreated());
        String token = loginToken("ana@example.com");
        mvc.perform(get("/api/users/me").param("access_token", token))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me").cookie(new jakarta.servlet.http.Cookie("access_token", token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsNotFoundForAValidTokenWhoseSubjectWasDeleted() throws Exception {
        Instant now = Instant.now();
        String token = sign("999", now.minusSeconds(1), now.plusSeconds(899));
        mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"short", "            ", "ááááááááááááááááááááááááááááááááááááá"})
    void validatesPasswordLengthInCharactersAndUtf8Bytes(String password) throws Exception {
        request("/api/auth/register", Map.of("name", "Ana", "email", "ana@example.com", "password", password))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[0].field").value("password"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM banking.users", Integer.class)).isZero();
    }

    @Test
    void rejectsMalformedBodiesInvalidEmailAndRoleInjection() throws Exception {
        request("/api/auth/register", Map.of("name", "Ana", "email", "invalid", "password", PASSWORD))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details[0].field").value("email"));
        request("/api/auth/register", Map.of("name", "Ana", "email", "ana@example.com", "password", PASSWORD, "role", "ADMIN"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details[0].field").value("body"));
        mvc.perform(fromClient(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{bad-json")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details[0].field").value("body"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a@b..com", "a..b@example.com", "user@-example.com"})
    void rejectsInvalidEmailAddressesBeyondBasicDomainNormalization(String email) throws Exception {
        request("/api/auth/register", Map.of("name", "Ana", "email", email, "password", PASSWORD))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details[0].field").value("email"));
    }

    @Test
    void localizesTopLevelAndFieldErrorsAndSecurityFailures() throws Exception {
        mvc.perform(fromClient(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "en").content("{}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The request contains invalid data."))
                .andExpect(jsonPath("$.details[0].message").value("Enter a valid email of up to 254 characters."));
        mvc.perform(get("/api/users/me").header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Authentication is required."));
        mvc.perform(get("/api/users/me").header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Autenticação necessária."));
    }

    @Test
    void enforcesTheDefaultRateLimitInTheActualSecurityChain() throws Exception {
        for (int attempt = 0; attempt < 10; attempt++) {
            request("/api/auth/login", Map.of("email", "unknown@example.com", "password", PASSWORD))
                    .andExpect(status().isUnauthorized());
        }
        request("/api/auth/login", Map.of("email", "unknown@example.com", "password", PASSWORD))
                .andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("AUTH_RATE_LIMITED"));
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
    }

    @Test
    void rejectsUnsupportedMediaAndMethodsWithoutTurningThemIntoServerErrors() throws Exception {
        mvc.perform(fromClient(post("/api/auth/login").contentType(MediaType.TEXT_PLAIN).content("test")))
                .andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        mvc.perform(get("/api/auth/login")).andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("HTTP_METHOD_NOT_ALLOWED"));
    }

    private int registerAfterSignal(CountDownLatch signal) throws Exception {
        if (!signal.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent registration was not started");
        }
        return registration("race@example.com").andReturn().getResponse().getStatus();
    }

    private ResultActions registration(String email) throws Exception {
        return request("/api/auth/register", Map.of("name", "Ana", "email", email, "password", PASSWORD));
    }

    private ResultActions request(String path, Map<String, String> body) throws Exception {
        return mvc.perform(fromClient(post(path).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body))));
    }

    private MockHttpServletRequestBuilder fromClient(MockHttpServletRequestBuilder request) {
        return request.with(incoming -> { incoming.setRemoteAddr(clientAddress); return incoming; });
    }

    private String loginToken(String email) throws Exception {
        String response = request("/api/auth/login", Map.of("email", email, "password", PASSWORD))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900)).andReturn().getResponse().getContentAsString();
        JsonNode json = mapper.readTree(response);
        assertThat(json.size()).isEqualTo(3);
        return json.get("accessToken").asText();
    }

    private String sign(String subject, Instant issuedAt, Instant expiresAt) {
        var claims = JwtClaimsSet.builder().issuer("finora").audience(List.of("finora-web"))
                .subject(subject).issuedAt(issuedAt).expiresAt(expiresAt).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
