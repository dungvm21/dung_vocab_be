package com.example.quizlet.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.UUID;

/**
 * Full-context integration tests against a real PostgreSQL (Testcontainers).
 *
 * A single static container is shared by the whole suite (one boot of
 * Postgres for all integration tests). Flyway applies V1–V8 on the virgin
 * database at context startup — which also exercises Hibernate
 * {@code ddl-auto=validate} against the migrated schema.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
public abstract class IntegrationTestBase {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("quizlet_fake_it")
            .withUsername("test")
            .withPassword("test");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    protected JdbcTemplate jdbc;

    /** Unique suffix so tests never collide (the container DB persists across tests). */
    protected static String uniq() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
