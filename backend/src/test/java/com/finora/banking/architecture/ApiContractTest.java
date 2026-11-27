package com.finora.banking.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.finora.banking.adapter.in.web.dto.TokenResponse;
import com.finora.banking.adapter.in.web.dto.UserProfileResponse;
import com.finora.banking.adapter.in.web.dto.AccountResponse;
import com.finora.banking.adapter.in.web.dto.AccountPageResponse;
import com.finora.banking.adapter.in.web.dto.TransactionResponse;
import com.finora.banking.adapter.in.web.dto.PaginationResponse;
import com.finora.banking.adapter.in.web.dto.TransactionPageResponse;
import com.finora.banking.adapter.in.web.dto.NotificationResponse;
import com.finora.banking.adapter.in.web.dto.NotificationPageResponse;
import com.finora.banking.adapter.in.web.exception.ApiErrorCode;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

class ApiContractTest {

    @Test
    void packagedContractIsIdenticalToTheSingleSourceYaml() throws Exception {
        Path source = Path.of(System.getProperty("basedir", "."), "..", "docs", "openapi.yaml");
        try (var packaged = getClass().getResourceAsStream("/static/docs/openapi.yaml")) {
            assertThat(packaged).isNotNull();
            assertThat(packaged.readAllBytes()).isEqualTo(Files.readAllBytes(source));
        }
        assertThat(((Map<?, ?>) ((List<?>) load("openapi.yaml").get("servers")).getFirst()).get("url"))
                .isEqualTo("/");
    }

    @Test
    void keepsErrorCodesStatusesTranslationsAndOpenApiInSync() throws Exception {
        Map<?, ?> catalog = load("error-catalog.yaml");
        Map<?, ?> errors = (Map<?, ?>) catalog.get("errors");
        var messages = new ResourceBundleMessageSource();
        messages.setBasename("messages");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);
        assertThat(errors).hasSize(ApiErrorCode.values().length);
        for (ApiErrorCode code : ApiErrorCode.values()) {
            Map<?, ?> entry = (Map<?, ?>) errors.get(code.name());
            assertThat(entry).isNotNull();
            assertThat(entry.get("status")).isEqualTo(code.status().value());
            assertThat(entry.get("messageKey")).isEqualTo(code.messageKey());
            for (Locale locale : List.of(Locale.forLanguageTag("pt-BR"), Locale.ENGLISH)) {
                assertThat(messages.getMessage(code.messageKey(), null, locale)).isNotBlank();
            }
        }
        Map<?, ?> schemas = schemas();
        Map<?, ?> apiError = (Map<?, ?>) schemas.get("ApiError");
        Map<?, ?> properties = (Map<?, ?>) apiError.get("properties");
        Map<?, ?> codeProperty = (Map<?, ?>) properties.get("code");
        assertThat(((List<?>) codeProperty.get("enum")).stream().map(Object::toString).toList())
                .containsExactlyInAnyOrderElementsOf(Arrays.stream(ApiErrorCode.values()).map(Enum::name).toList());
    }

    @Test
    void responseDtoFieldsMatchTheClosedOpenApiSchemas() throws Exception {
        Map<?, ?> schemas = schemas();
        assertRecordSchema(UserProfileResponse.class, (Map<?, ?>) schemas.get("UserProfile"));
        assertRecordSchema(TokenResponse.class, (Map<?, ?>) schemas.get("TokenResponse"));
        assertRecordSchema(AccountResponse.class, (Map<?, ?>) schemas.get("Account"));
        assertRecordSchema(TransactionResponse.class, (Map<?, ?>) schemas.get("Transaction"));
        assertRecordSchema(AccountPageResponse.class, (Map<?, ?>) schemas.get("AccountPage"));
        assertRecordSchema(PaginationResponse.class, (Map<?, ?>) schemas.get("Pagination"));
        assertRecordSchema(TransactionPageResponse.class, (Map<?, ?>) schemas.get("TransactionPage"));
        assertRecordSchema(NotificationResponse.class, (Map<?, ?>) schemas.get("Notification"));
        assertRecordSchema(NotificationPageResponse.class, (Map<?, ?>) schemas.get("NotificationPage"));
        assertThat(Arrays.stream(UserProfileResponse.class.getRecordComponents()).map(RecordComponent::getName))
                .doesNotContain("password", "passwordHash");
    }

    private void assertRecordSchema(Class<?> type, Map<?, ?> schema) {
        Map<?, ?> properties = (Map<?, ?>) schema.get("properties");
        assertThat(schema.get("additionalProperties")).isEqualTo(false);
        assertThat(properties.keySet().stream().map(Object::toString).toList()).containsExactlyInAnyOrderElementsOf(
                Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName).toList());
    }

    private Map<?, ?> schemas() throws Exception {
        Map<?, ?> components = (Map<?, ?>) load("openapi.yaml").get("components");
        return (Map<?, ?>) components.get("schemas");
    }

    private Map<?, ?> load(String file) throws Exception {
        var options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        Path contract = Path.of(System.getProperty("basedir", "."), "..", "docs", file);
        try (var reader = Files.newBufferedReader(contract, StandardCharsets.UTF_8)) {
            return new Yaml(new SafeConstructor(options)).load(reader);
        }
    }
}
