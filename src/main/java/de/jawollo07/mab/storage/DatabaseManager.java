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
 * Owns the application's HikariCP pool. The pool is created once during
 * plugin startup and closed only after queued data operations have drained.
 */
public final class DatabaseManager {
    private final MobArmeeBattle plugin;
    private HikariDataSource dataSource;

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

        if (host.isBlank() || port < 1 || port > 65535) {
            throw new IllegalStateException("Ungültiger Datenbank-Host oder Port in config.yml.");
        }
        if (type.equals("mysql")
                && !Set.of("DISABLED", "PREFERRED", "REQUIRED", "VERIFY_CA", "VERIFY_IDENTITY")
                .contains(sslMode.toUpperCase(Locale.ROOT))) {
            throw new IllegalStateException("Ungültiger MySQL-SSL-Modus: " + sslMode);
        }
        if (type.equals("mariadb")
                && !Set.of("DISABLED", "TRUST", "VERIFY_CA", "VERIFY_FULL")
                .contains(sslMode.toUpperCase(Locale.ROOT))) {
            throw new IllegalStateException("Ungültiger MariaDB-SSL-Modus: " + sslMode);
        }

        if (!name.matches("[A-Za-z0-9_]+")) {
            throw new IllegalStateException("Ungültiger Datenbankname. Erlaubt sind nur Buchstaben, Zahlen und Unterstriche.");
        }
        if (username.isBlank()) {
            throw new IllegalStateException("Datenbank-Benutzername fehlt (database.username in config.yml).");
        }
        if (password.isBlank()) {
            throw new IllegalStateException("Datenbank-Passwort fehlt (database.password in config.yml).");
        }

        HikariConfig config = new HikariConfig();
        String jdbcScheme = type.equals("mariadb") ? "jdbc:mariadb://" : "jdbc:mysql://";
        config.setJdbcUrl(jdbcScheme + host + ":" + port + "/" + name
                + "?sslMode=" + sslMode + "&serverTimezone=UTC");
        config.setUsername(username);
        config.setPassword(password);
        config.setPoolName("MobArmeeBattle-Database");
        config.setMaximumPoolSize(plugin.getConfig().getInt("database.pool.maximumPoolSize", 10));
        config.setMinimumIdle(plugin.getConfig().getInt("database.pool.minimumIdle", 2));
        config.setConnectionTimeout(plugin.getConfig().getLong("database.pool.connectionTimeout", 5000L));
        config.setValidationTimeout(plugin.getConfig().getLong("database.pool.validationTimeout", 3000L));
        config.setIdleTimeout(plugin.getConfig().getLong("database.pool.idleTimeout", 600000L));
        config.setMaxLifetime(plugin.getConfig().getLong("database.pool.maxLifetime", 1800000L));
        config.setInitializationFailTimeout(10000L);

        HikariDataSource newDataSource = new HikariDataSource(config);
        try (Connection ignored = newDataSource.getConnection()) {
            dataSource = newDataSource;
            plugin.getLogger().info("Datenbankverbindung hergestellt (Pool: "
                    + config.getMaximumPoolSize() + " Verbindungen).");
        } catch (SQLException exception) {
            newDataSource.close();
            throw new IllegalStateException("Datenbankverbindung fehlgeschlagen.", exception);
        }
    }

    private String setting(String key, String fallback) {
        return plugin.getConfig().getString("database." + key, fallback).trim();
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
