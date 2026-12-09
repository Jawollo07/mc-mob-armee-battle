package de.jawollo07.mab.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import de.jawollo07.mab.MobArmeeBattle;

import java.sql.Connection;
import java.sql.SQLException;

public final class DatabaseManager {
    private final MobArmeeBattle plugin;
    private HikariDataSource dataSource;

    public DatabaseManager(MobArmeeBattle plugin) {
        this.plugin = plugin;
    }

    public void connect() {
        String host = plugin.getConfig().getString("database.host", "localhost");
        int port = plugin.getConfig().getInt("database.port", 3306);
        String name = plugin.getConfig().getString("database.name", "mob_army_battle");
        String username = plugin.getConfig().getString("database.username", "root");
        String password = plugin.getConfig().getString("database.password", "password");

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + name
                + "?useSSL=false&serverTimezone=UTC");
        config.setUsername(username);
        config.setPassword(password);
        config.setPoolName("MAB-HikariPool");
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setConnectionTimeout(5000);

        dataSource = new HikariDataSource(config);

        try (Connection ignored = dataSource.getConnection()) {
            plugin.getLogger().info("Datenbankverbindung hergestellt.");
        } catch (SQLException e) {
            close();
            throw new IllegalStateException("Datenbankverbindung fehlgeschlagen.", e);
        }
    }

    public Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            throw new SQLException("Datenbankverbindung ist nicht verfügbar.");
        }
        return dataSource.getConnection();
    }

    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
