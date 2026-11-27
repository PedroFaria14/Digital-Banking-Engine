package com.finora.banking.infrastructure;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import com.finora.banking.infrastructure.security.SecurityConfiguration;
import com.finora.banking.infrastructure.security.JwtConfiguration;
import com.finora.banking.infrastructure.config.WebConfiguration;
import com.finora.banking.adapter.in.web.exception.ErrorResponses;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

// Test the real Actuator routes and security without claiming a real database connection.
@SpringBootTest(classes = OperationalHealthTest.HealthApplication.class, properties = {
        "spring.autoconfigure.exclude="
                + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration"
})
@AutoConfigureMockMvc
@Import(OperationalHealthTest.DatabaseHealthStub.class)
class OperationalHealthTest {

    @Configuration(proxyBeanMethods = false)
    @TestComponent
    @EnableAutoConfiguration(exclude = UserDetailsServiceAutoConfiguration.class)
    @Import({SecurityConfiguration.class, JwtConfiguration.class, WebConfiguration.class, ErrorResponses.class, DatabaseHealthStub.class})
    static class HealthApplication {}

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AtomicBoolean databaseAvailable;

    @AfterEach
    void restoreDatabaseHealth() {
        databaseAvailable.set(true);
    }

    @Test
    void exposesPublicReadinessWithoutInternalDetails() throws Exception {
        mvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"UP\"}", JsonCompareMode.STRICT));
    }

    @Test
    void returnsServiceUnavailableWhenTheDatabaseHealthCheckFails() throws Exception {
        databaseAvailable.set(false);

        mvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().json("{\"status\":\"DOWN\"}", JsonCompareMode.STRICT));
    }

    @Test
    void keepsLivenessIndependentOfDatabaseAvailability() throws Exception {
        databaseAvailable.set(false);

        mvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"UP\"}", JsonCompareMode.STRICT));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class DatabaseHealthStub {

        @Bean
        AtomicBoolean databaseAvailable() {
            return new AtomicBoolean(true);
        }

        @Bean("dbHealthIndicator")
        HealthIndicator databaseHealthIndicator(AtomicBoolean databaseAvailable) {
            return () -> databaseAvailable.get()
                    ? Health.up().withDetail("database", "test-only-stub").build()
                    : Health.down().withDetail("error", "test-only-stub").build();
        }
    }
}
