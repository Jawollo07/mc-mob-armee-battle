package de.jawollo07.mab.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import de.jawollo07.mab.MobArmeeBattle;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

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

        String type = setting("type", "MAB_DB_TYPE", "mysql").toLowerCase(java.util.Locale.ROOT);
        if (!type.equals("mysql") && !type.equals("mariadb")) {
            throw new IllegalStateException("database.type muss 'mysql' oder 'mariadb' sein.");
        }

        String host = setting("host", "MAB_DB_HOST", "localhost");
        int port = integerSetting("port", "MAB_DB_PORT", 3306);
        String name = setting("name", "MAB_DB_NAME", "mob_army_battle");
        String username = setting("username", "MAB_DB_USERNAME", "mab_user");
        String password = setting("password", "MAB_DB_PASSWORD", "");
        String sslMode = setting("sslMode", "MAB_DB_SSL_MODE", type.equals("mysql") ? "PREFERRED" : "trust");
        if (host.isBlank() || port < 1 || port > 65535) {
            throw new IllegalStateException("Ungültiger Datenbank-Host oder Port.");
        }
        if (type.equals("mysql")
                && !java.util.Set.of("DISABLED", "PREFERRED", "REQUIRED", "VERIFY_CA", "VERIFY_IDENTITY").contains(sslMode.toUpperCase(java.util.Locale.ROOT))) {
            throw new IllegalStateException("Ungültiger MySQL-SSL-Modus: " + sslMode);
        }

        if (!name.matches("[A-Za-z0-9_]+")) {
            throw new IllegalStateException("Ungültiger Datenbankname. Erlaubt sind nur Buchstaben, Zahlen und Unterstriche.");
        }
        if (username.isBlank()) {
            throw new IllegalStateException("Datenbank-Benutzername fehlt (database.username oder MAB_DB_USERNAME).");
        }
        if (password.isBlank()) {
            throw new IllegalStateException("Datenbank-Passwort fehlt. Bitte database.password oder MAB_DB_PASSWORD setzen.");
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

    private String setting(String key, String environmentVariable, String fallback) {
        String environmentValue = System.getenv(environmentVariable);
        if (environmentValue != null && !environmentValue.isBlank()) {
            return environmentValue.trim();
        }
        return plugin.getConfig().getString("database." + key, fallback);
    }

    private int integerSetting(String key, String environmentVariable, int fallback) {
        String environmentValue = System.getenv(environmentVariable);
        if (environmentValue != null && !environmentValue.isBlank()) {
            try {
                return Integer.parseInt(environmentValue.trim());
            } catch (NumberFormatException exception) {
                throw new IllegalStateException("Ungültiger Wert für " + environmentVariable, exception);
            }
        }
        return plugin.getConfig().getInt("database." + key, fallback);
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
