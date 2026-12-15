package de.jawollo07.mab.teams;

import de.jawollo07.mab.MobArmeeBattle;
import de.jawollo07.mab.storage.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Performs synchronous SQL operations for teams.
 * Call these methods from an asynchronous task if invoked by a server event or command.
 */
public final class TeamDataManager {
    private static final String MEMBERSHIP_LOCK = "mab:team-membership";

    private final MobArmeeBattle plugin;
    private final DatabaseManager databaseManager;

    public TeamDataManager(MobArmeeBattle plugin, DatabaseManager databaseManager) {
        this.plugin = plugin;
        this.databaseManager = databaseManager;
    }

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

    public List<Team> loadTeams() throws SQLException {
        String sql = "SELECT id, name, color, members FROM teams ORDER BY id";
        List<Team> teams = new ArrayList<>();

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                teams.add(new Team(
                        result.getLong("id"),
                        result.getString("name"),
                        result.getString("color"),
                        parseMembers(result.getString("members"))
                ));
            }
        }

        return List.copyOf(teams);
    }

    public Team createTeam(String name, String color) throws SQLException {
        name = validateName(name);
        color = validateColor(color);

        String sql = """
                INSERT INTO teams (name, color, members)
                VALUES (?, ?, JSON_ARRAY())
                """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, color);

            if (statement.executeUpdate() != 1) {
                throw new SQLException("Team konnte nicht erstellt werden.");
            }

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Die Datenbank hat keine Team-ID zurückgegeben.");
                }
                return new Team(keys.getLong(1), name, color);
            }
        }
    }

    public boolean deleteTeam(String name) throws SQLException {
        String sql = "DELETE FROM teams WHERE name = ?";

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, validateName(name));
            return statement.executeUpdate() > 0;
        }
    }

    /**
     * A database advisory lock serializes membership changes across plugin instances.
     * This preserves the one-team-per-player rule despite storing members in JSON.
     */
    public void addPlayerToTeam(UUID playerId, String teamName) throws SQLException {
        if (playerId == null) {
            throw new IllegalArgumentException("Player UUID must not be null.");
        }
        teamName = validateName(teamName);

        try (Connection connection = databaseManager.getConnection()) {
            acquireMembershipLock(connection);
            try {
                if (!teamExists(connection, teamName)) {
                    throw new SQLException("Team '" + teamName + "' existiert nicht.");
                }

                String existingTeam = findTeamContainingPlayer(connection, playerId);
                if (existingTeam != null) {
                    if (existingTeam.equalsIgnoreCase(teamName)) {
                        return;
                    }
                    throw new SQLException("Spieler ist bereits Mitglied des Teams '" + existingTeam + "'.");
                }

                String sql = """
                        UPDATE teams
                        SET members = JSON_ARRAY_APPEND(members, '$', ?)
                        WHERE name = ?
                          AND JSON_CONTAINS(members, JSON_QUOTE(?)) = 0
                        """;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, playerId.toString());
                    statement.setString(2, teamName);
                    statement.setString(3, playerId.toString());
                    statement.executeUpdate();
                }
            } finally {
                releaseMembershipLock(connection);
            }
        }
    }

    public void removePlayerFromTeam(UUID playerId, String teamName) throws SQLException {
        if (playerId == null) {
            throw new IllegalArgumentException("Player UUID must not be null.");
        }
        teamName = validateName(teamName);

        String sql = """
                UPDATE teams
                SET members = JSON_REMOVE(
                    members,
                    JSON_UNQUOTE(JSON_SEARCH(members, 'one', ?))
                )
                WHERE name = ?
                  AND JSON_CONTAINS(members, JSON_QUOTE(?)) = 1
                """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, playerId.toString());
            statement.setString(2, teamName);
            statement.setString(3, playerId.toString());

            int updated = statement.executeUpdate();
            if (updated == 0 && !teamExists(connection, teamName)) {
                throw new SQLException("Team '" + teamName + "' existiert nicht.");
            }
        }
    }

    public boolean teamExists(String name) throws SQLException {
        try (Connection connection = databaseManager.getConnection()) {
            return teamExists(connection, validateName(name));
        }
    }

    private boolean teamExists(Connection connection, String name) throws SQLException {
        String sql = "SELECT 1 FROM teams WHERE name = ? LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private String findTeamContainingPlayer(Connection connection, UUID playerId) throws SQLException {
        String sql = """
                SELECT name
                FROM teams
                WHERE JSON_CONTAINS(members, JSON_QUOTE(?)) = 1
                LIMIT 1
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, playerId.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getString("name") : null;
            }
        }
    }

    private void acquireMembershipLock(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT GET_LOCK(?, 10)")) {
            statement.setString(1, MEMBERSHIP_LOCK);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next() || result.getInt(1) != 1) {
                    throw new SQLException("Team-Mitgliedschaft konnte nicht gesperrt werden (Timeout).");
                }
            }
        }
    }

    private void releaseMembershipLock(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT RELEASE_LOCK(?)")) {
            statement.setString(1, MEMBERSHIP_LOCK);
            statement.executeQuery().close();
        }
    }

    private Set<UUID> parseMembers(String json) throws SQLException {
        if (json == null) {
            throw new SQLException("Team-Mitgliederliste ist NULL.");
        }

        String value = json.trim();
        if (value.length() < 2 || value.charAt(0) != '[' || value.charAt(value.length() - 1) != ']') {
            throw new SQLException("Ungültiges JSON in teams.members: " + value);
        }

        String body = value.substring(1, value.length() - 1).trim();
        Set<UUID> members = new LinkedHashSet<>();
        if (body.isEmpty()) {
            return members;
        }

        for (String token : body.split(",", -1)) {
            String item = token.trim();
            if (item.length() < 2 || item.charAt(0) != '"' || item.charAt(item.length() - 1) != '"') {
                throw new SQLException("Ungültiger Eintrag in teams.members: " + item);
            }

            String uuidText = item.substring(1, item.length() - 1);
            try {
                UUID uuid = UUID.fromString(uuidText);
                if (!uuid.toString().equalsIgnoreCase(uuidText) || !members.add(uuid)) {
                    throw new IllegalArgumentException("UUID ist ungültig oder doppelt vorhanden.");
                }
            } catch (IllegalArgumentException exception) {
                throw new SQLException("Ungültige UUID in teams.members: " + uuidText, exception);
            }
        }

        return members;
    }

    private String validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Teamname darf nicht leer sein.");
        }
        String value = name.trim();
        if (value.length() > 32) {
            throw new IllegalArgumentException("Teamname darf maximal 32 Zeichen lang sein.");
        }
        return value;
    }

    private String validateColor(String color) {
        if (color == null || color.isBlank()) {
            throw new IllegalArgumentException("Teamfarbe darf nicht leer sein.");
        }
        String value = color.trim();
        if (value.length() > 32) {
            throw new IllegalArgumentException("Teamfarbe darf maximal 32 Zeichen lang sein.");
        }
        return value;
    }
}
