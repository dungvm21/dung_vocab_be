package com.example.quizlet.shared.infrastructure.persistence;

import com.example.quizlet.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Flyway V1–V11 applied cleanly to a virgin PostgreSQL database AND
 * Hibernate validate passed (a successful @SpringBootTest boot with
 * {@code ddl-auto=validate} IS the validate proof — every JPA entity was
 * checked against the migrated schema before this test ran).
 */
class FlywayMigrationIntegrationTest extends IntegrationTestBase {

    @Test
    void allMigrationsAppliedSuccessfully() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT version, description, success FROM flyway_schema_history " +
                "ORDER BY CAST(version AS INTEGER)"); // version is varchar — "10" sorts before "2" lexicographically

        assertThat(rows).extracting(r -> r.get("version"))
                .containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11");
        assertThat(rows).allSatisfy(r -> assertThat(r.get("success")).isEqualTo(true));
    }

    @Test
    void migratedTablesExist() {
        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables " +
                "WHERE table_schema = 'public' AND table_name IN " +
                "('users','decks','cards','card_progress','study_attempts'," +
                "'user_card_progress','refresh_tokens','deck_favorites','user_identities')", String.class);

        assertThat(tables).containsExactlyInAnyOrder(
                "users", "decks", "cards", "card_progress", "study_attempts",
                "user_card_progress", "refresh_tokens", "deck_favorites", "user_identities");
    }
}
