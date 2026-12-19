package com.locaflix.server.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class SqliteWalConfig {

    private static final String SQLITE_JDBC_PREFIX = "jdbc:sqlite:";
    private static final String IN_MEMORY_MARKER = ":memory:";

    public static final String PRAGMA_JOURNAL_MODE_WAL = "PRAGMA journal_mode=WAL";
    public static final String PRAGMA_SYNCHRONOUS_NORMAL = "PRAGMA synchronous=NORMAL";
    public static final String PRAGMA_BUSY_TIMEOUT = "PRAGMA busy_timeout=5000";
    public static final String PRAGMA_FOREIGN_KEYS_ON = "PRAGMA foreign_keys=ON";

    @Bean
    public static BeanPostProcessor sqliteDirectoryAndWalInitializer() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(final Object bean, final String beanName)
                    throws BeansException {
                if (bean instanceof final DataSourceProperties properties) {
                    ensureSqliteParentDirectoryExists(properties.getUrl());
                } else if (bean instanceof final DataSource dataSource) {
                    applyWalPragmasIfSqlite(dataSource);
                }
                return bean;
            }
        };
    }

    public static void ensureSqliteParentDirectoryExists(final String jdbcUrl) {
        if (jdbcUrl == null || !jdbcUrl.startsWith(SQLITE_JDBC_PREFIX)) {
            return;
        }
        String rawPath = jdbcUrl.substring(SQLITE_JDBC_PREFIX.length());
        final int queryIndex = rawPath.indexOf('?');
        if (queryIndex >= 0) {
            rawPath = rawPath.substring(0, queryIndex);
        }
        if (rawPath.isBlank() || IN_MEMORY_MARKER.equalsIgnoreCase(rawPath)) {
            return;
        }
        final Path parent = Path.of(rawPath).toAbsolutePath().normalize().getParent();
        if (parent != null && !Files.exists(parent)) {
            try {
                Files.createDirectories(parent);
                log.info("Created SQLite database parent directory path={}", parent);
            } catch (final IOException ex) {
                throw new UncheckedIOException("Failed to create SQLite directory: " + parent, ex);
            }
        }
    }

    private static void applyWalPragmasIfSqlite(final DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            final String productName = connection.getMetaData().getDatabaseProductName();
            if (productName == null || !productName.toLowerCase().contains("sqlite")) {
                return;
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute(PRAGMA_JOURNAL_MODE_WAL);
                statement.execute(PRAGMA_SYNCHRONOUS_NORMAL);
                statement.execute(PRAGMA_BUSY_TIMEOUT);
                statement.execute(PRAGMA_FOREIGN_KEYS_ON);
                log.info("Initialized SQLite connection with WAL mode, synchronous=NORMAL, busy_timeout=5000, foreign_keys=ON");
            }
        } catch (final SQLException ex) {
            throw new IllegalStateException("Failed to initialize SQLite WAL pragmas", ex);
        }
    }
}
