package com.locaflix.server.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SqliteWalConfigIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureTempSqlite(final DynamicPropertyRegistry registry) {
        final Path dbPath = tempDir.resolve("nested/locaflix-wal-test.db");
        registry.add("spring.datasource.url",
                () -> "jdbc:sqlite:" + dbPath.toAbsolutePath() + "?journal_mode=WAL&synchronous=NORMAL&busy_timeout=5000&foreign_keys=ON");
    }

    @Autowired
    private DataSource dataSource;

    @Test
    void shouldEnableSqliteWalPragmasAndApplyLiquibaseSchema_whenApplicationStarts() throws Exception {
        // Given / When
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {

            final String journalMode = querySingleString(statement, "PRAGMA journal_mode");
            final int foreignKeys = querySingleInt(statement, "PRAGMA foreign_keys");
            final int busyTimeout = querySingleInt(statement, "PRAGMA busy_timeout");

            final Set<String> tables = new HashSet<>();
            try (ResultSet rs = statement.executeQuery(
                    "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'")) {
                while (rs.next()) {
                    tables.add(rs.getString("name").toLowerCase(Locale.ROOT));
                }
            }

            // Then
            assertThat(journalMode).isEqualToIgnoringCase("wal");
            assertThat(foreignKeys).isEqualTo(1);
            assertThat(busyTimeout).isEqualTo(5000);
            assertThat(tables).contains(
                    "users",
                    "device_pairing_codes",
                    "series",
                    "seasons",
                    "media_items",
                    "subtitle_tracks",
                    "playback_progress",
                    "databasechangelog");
        }
    }

    private static String querySingleString(final Statement statement, final String sql) throws Exception {
        try (ResultSet rs = statement.executeQuery(sql)) {
            assertThat(rs.next()).isTrue();
            return rs.getString(1);
        }
    }

    private static int querySingleInt(final Statement statement, final String sql) throws Exception {
        try (ResultSet rs = statement.executeQuery(sql)) {
            assertThat(rs.next()).isTrue();
            return rs.getInt(1);
        }
    }
}
