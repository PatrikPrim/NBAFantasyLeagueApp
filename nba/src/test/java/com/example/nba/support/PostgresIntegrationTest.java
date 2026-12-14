package com.example.nba.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base for tests that need the real application on a real PostgreSQL. The database runs in a
 * throwaway Docker container (same major version as development), so tests never touch the dev
 * database and always start from an empty schema that Hibernate creates.
 *
 * <p>One container is started for the whole test run and shared by every subclass (Spring also
 * reuses one application context for them, since their configuration is identical). Without
 * Docker these tests are skipped rather than failed, so the unit tests still run anywhere.
 *
 * <p>Scheduled jobs are switched off: the draft clock must not auto-pick in the middle of a test.
 * Data created by one test stays for the rest of the run, so tests use unique names and assert on
 * their own rows rather than on table-wide counts.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@Import(TestData.class)
@TestPropertySource(properties = {
        "app.scheduling.enabled=false",
        "spring.jpa.show-sql=false",
        "logging.level.org.springframework.security=INFO"
})
public abstract class PostgresIntegrationTest {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        // Started lazily here (not in a static block), so a missing Docker only skips the tests.
        if (!POSTGRES.isRunning()) {
            POSTGRES.start();
        }
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }
}
