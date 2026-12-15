package de.jawollo07.mab.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import de.jawollo07.mab.MobArmeeBattle;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Owns the application's HikariCP pool.
 */
public final class DatabaseManager {
    private final MobArmeeBattle plugin;
    private volatile HikariDataSource dataSource;

    public DatabaseManager(MobArmeeBattle plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    public synchronized void connect() {
        if (dataSource != null && !dataSource.isClosed()) {
            return;
        }

        String type = setting("type", "mysql").toLowerCase(Locale.ROOT);
        if (!type.equals("mysql") && !type.equals("mariadb")) {
            throw new IllegalStateException("database.type muss 'mysql' oder 'mariadb' sein.");
        }

        String host = setting("host", "localhost");
        int port = plugin.getConfig().getInt("database.port", 3306);
        String name = setting("name", "mob_army_battle");
        String username = setting("username", "mab_user");
        String password = setting("password", "");
        String sslMode = setting("sslMode", type.equals("mysql") ? "PREFERRED" : "trust");
        String jdbcSslMode = normalizeSslMode(type, sslMode);

        if (host.isBlank() || host.contains("/") || host.contains("?") || host.contains("#")
                || host.chars().anyMatch(Character::isWhitespace) || port < 1 || port > 65535) {
            throw new IllegalStateException("Ungültiger Datenbank-Host oder Port in config.yml.");
        }
        if (!name.matches("[A-Za-z0-9_]+")) {
            throw new IllegalStateException(
                    "Ungültiger Datenbankname. Erlaubt sind nur Buchstaben, Zahlen und Unterstriche.");
        }
        if (username.isBlank()) {
            throw new IllegalStateException("Datenbank-Benutzername fehlt (database.username in config.yml).");
        }
        if (password.isBlank()) {
            throw new IllegalStateException("Datenbank-Passwort fehlt (database.password in config.yml).");
        }

        int maximumPoolSize = plugin.getConfig().getInt("database.pool.maximumPoolSize", 10);
        int minimumIdle = plugin.getConfig().getInt("database.pool.minimumIdle", 2);
        long connectionTimeout = plugin.getConfig().getLong("database.pool.connectionTimeout", 5000L);
        long validationTimeout = plugin.getConfig().getLong("database.pool.validationTimeout", 3000L);
        long idleTimeout = plugin.getConfig().getLong("database.pool.idleTimeout", 600000L);
        long maxLifetime = plugin.getConfig().getLong("database.pool.maxLifetime", 1800000L);

        if (maximumPoolSize < 1 || maximumPoolSize > 100
                || minimumIdle < 0 || minimumIdle > maximumPoolSize
                || connectionTimeout < 250
                || validationTimeout < 250 || validationTimeout >= connectionTimeout
                || idleTimeout < 10_000
                || maxLifetime < 30_000) {
            throw new IllegalStateException("Ungültige HikariCP-Pool-Einstellungen in config.yml.");
        }

        HikariConfig config = new HikariConfig();
        String jdbcScheme = type.equals("mariadb") ? "jdbc:mariadb://" : "jdbc:mysql://";
        config.setJdbcUrl(jdbcScheme + host + ":" + port + "/" + name
                + "?sslMode=" + jdbcSslMode + "&serverTimezone=UTC");
        config.setUsername(username);
        config.setPassword(password);
        config.setPoolName("MobArmeeBattle-Database");
        config.setMaximumPoolSize(maximumPoolSize);
        config.setMinimumIdle(minimumIdle);
        config.setConnectionTimeout(connectionTimeout);
        config.setValidationTimeout(validationTimeout);
        config.setIdleTimeout(idleTimeout);
        config.setMaxLifetime(maxLifetime);
        config.setInitializationFailTimeout(10_000L);

        HikariDataSource newDataSource = new HikariDataSource(config);
        try (Connection ignored = newDataSource.getConnection()) {
            dataSource = newDataSource;
            plugin.getLogger().info("Datenbankverbindung hergestellt (Pool: "
                    + maximumPoolSize + " Verbindungen).");
        } catch (SQLException exception) {
            newDataSource.close();
            throw new IllegalStateException("Datenbankverbindung fehlgeschlagen.", exception);
        }
    }

    private String normalizeSslMode(String type, String sslMode) {
        String normalized = sslMode.toUpperCase(Locale.ROOT);
        if (type.equals("mysql")) {
            if (!Set.of("DISABLED", "PREFERRED", "REQUIRED", "VERIFY_CA", "VERIFY_IDENTITY")
                    .contains(normalized)) {
                throw new IllegalStateException("Ungültiger MySQL-SSL-Modus: " + sslMode);
            }
            return normalized;
        }

        return switch (normalized) {
            case "DISABLED" -> "disable";
            case "TRUST" -> "trust";
            case "VERIFY_CA" -> "verify-ca";
            case "VERIFY_FULL" -> "verify-full";
            default -> throw new IllegalStateException("Ungültiger MariaDB-SSL-Modus: " + sslMode);
        };
    }

    private String setting(String key, String fallback) {
        String value = plugin.getConfig().getString("database." + key);
        return value == null ? fallback : value.trim();
    }

    public Connection getConnection() throws SQLException {
        HikariDataSource current = dataSource;
        if (current == null || current.isClosed()) {
            throw new SQLException("Datenbankverbindung ist nicht verfügbar.");
        }
        return current.getConnection();
    }

    public synchronized void close() {
        if (dataSource != null) {
            dataSource.close();
            dataSource = null;
        }
    }
}
