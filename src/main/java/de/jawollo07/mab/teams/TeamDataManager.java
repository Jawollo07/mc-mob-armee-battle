
package de.jawollo07.mab.teams;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

import de.jawollo07.mab.MobArmeeBattle;
import de.jawollo07.mab.storage.DatabaseManager;

public class TeamDataManager {

    private final MobArmeeBattle plugin;
    private final DatabaseManager databaseManager;

    public TeamDataManager(MobArmeeBattle plugin, DatabaseManager databaseManager) {
        this.plugin = plugin;
        this.databaseManager = databaseManager;
    }

    /**
     * Erstellt die Teams-Tabelle, falls sie noch nicht existiert.
     */
    public void setup() throws SQLException {
        String sql = """
            CREATE TABLE IF NOT EXISTS teams (
                id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
                name VARCHAR(32) NOT NULL,
                color VARCHAR(32) NOT NULL,
                members JSON NOT NULL,

                created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    ON UPDATE CURRENT_TIMESTAMP,

                PRIMARY KEY (id),
                UNIQUE KEY uk_teams_name (name)
            )
        """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.executeUpdate();
        }

        plugin.getLogger().info("Team-Datenbank erfolgreich initialisiert.");
    }

    /**
     * Erstellt ein neues Team.
     */
    public void createTeam(String name, String color) throws SQLException {
        name = validateName(name);
        color = validateColor(color);

        String sql = """
            INSERT INTO teams (name, color, members)
            VALUES (?, ?, JSON_ARRAY())
        """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, name);
            statement.setString(2, color);

            statement.executeUpdate();
        }
    }

    /**
     * Löscht ein Team anhand seines Namens.
     */
    public void deleteTeam(String name) throws SQLException {
        name = validateName(name);

        String sql = """
            DELETE FROM teams
            WHERE name = ?
        """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, name);
            statement.executeUpdate();
        }
    }

    /**
     * Fügt einen Spieler anhand seiner UUID einem Team hinzu.
     * Bereits vorhandene UUIDs werden nicht erneut hinzugefügt.
     */
    public void addPlayerToTeam(String playerUuid, String teamName) throws SQLException {
        playerUuid = validateUuid(playerUuid);
        teamName = validateName(teamName);

        String sql = """
            UPDATE teams
            SET members = JSON_ARRAY_APPEND(members, '$', ?)
            WHERE name = ?
              AND JSON_CONTAINS(members, JSON_QUOTE(?)) = 0
        """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, playerUuid);
            statement.setString(2, teamName);
            statement.setString(3, playerUuid);

            int updated = statement.executeUpdate();

            if (updated == 0 && !teamExists(connection, teamName)) {
                throw new SQLException("Team '" + teamName + "' existiert nicht.");
            }
        }
    }

    /**
     * Entfernt einen Spieler anhand seiner UUID aus einem Team.
     */
    public void removePlayerFromTeam(String playerUuid, String teamName) throws SQLException {
        playerUuid = validateUuid(playerUuid);
        teamName = validateName(teamName);

        String sql = """
            UPDATE teams
            SET members = JSON_REMOVE(
                members,
                JSON_UNQUOTE(
                    JSON_SEARCH(members, 'one', ?)
                )
            )
            WHERE name = ?
              AND JSON_CONTAINS(members, JSON_QUOTE(?)) = 1
        """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, playerUuid);
            statement.setString(2, teamName);
            statement.setString(3, playerUuid);

            statement.executeUpdate();
        }
    }

    /**
     * Prüft, ob ein Team existiert.
     */
    public boolean teamExists(String name) throws SQLException {
        name = validateName(name);

        try (Connection connection = databaseManager.getConnection()) {
            return teamExists(connection, name);
        }
    }

    private boolean teamExists(Connection connection, String name) throws SQLException {
        String sql = """
            SELECT 1
            FROM teams
            WHERE name = ?
            LIMIT 1
        """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);

            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private String validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Teamname darf nicht leer sein.");
        }

        name = name.trim();

        if (name.length() > 32) {
            throw new IllegalArgumentException("Teamname darf maximal 32 Zeichen lang sein.");
        }

        return name;
    }

    private String validateColor(String color) {
        if (color == null || color.isBlank()) {
            throw new IllegalArgumentException("Teamfarbe darf nicht leer sein.");
        }

        color = color.trim();

        if (color.length() > 32) {
            throw new IllegalArgumentException("Teamfarbe darf maximal 32 Zeichen lang sein.");
        }

        return color;
    }

    private String validateUuid(String uuid) {
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("Spieler-UUID darf nicht leer sein.");
        }

        try {
            UUID parsed = UUID.fromString(uuid.trim());

            if (!parsed.toString().equalsIgnoreCase(uuid.trim())) {
                throw new IllegalArgumentException("Ungültige Spieler-UUID: " + uuid);
            }

            return parsed.toString();
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Ungültige Spieler-UUID: " + uuid, e);
        }
    }
}