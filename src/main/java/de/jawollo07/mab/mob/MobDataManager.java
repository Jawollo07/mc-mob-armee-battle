package de.jawollo07.mab.mob;

import de.jawollo07.mab.MobArmeeBattle;
import de.jawollo07.mab.storage.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MobDataManager {
    private final MobArmeeBattle plugin = MobArmeeBattle.getInstance();
    private final DatabaseManager databaseManager = MobArmeeBattle.getDatabaseManager();

    public void setup() {
        String sql = """
                CREATE TABLE IF NOT EXISTS player_mobs (
                    player_uuid VARCHAR(36) NOT NULL,
                    numeric_id INT NOT NULL,
                    minecraft_id VARCHAR(64) NOT NULL,
                    name VARCHAR(64) NOT NULL,
                    amount INT NOT NULL DEFAULT 0,
                    PRIMARY KEY (player_uuid, minecraft_id)
                )
                """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Mob-Tabelle konnte nicht erstellt werden.", e);
        }
    }

    public void saveMobData(UUID playerId, String minecraftId) {
        int numericId = MobTypes.numericId(minecraftId);
        if (numericId < 0) return;

        String sql = """
                INSERT INTO player_mobs (player_uuid, numeric_id, minecraft_id, name, amount)
                VALUES (?, ?, ?, ?, 1)
                ON DUPLICATE KEY UPDATE amount = amount + 1
                """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, playerId.toString());
            statement.setInt(2, numericId);
            statement.setString(3, minecraftId);
            statement.setString(4, minecraftId);
            statement.executeUpdate();
        } catch (SQLException e) {
            logError("Speichern", e);
        }
    }

    public List<MobEntry> loadMobData(UUID playerId) {
        List<MobEntry> mobs = new ArrayList<>();
        String sql = """
                SELECT numeric_id, minecraft_id, name, amount
                FROM player_mobs WHERE player_uuid = ?
                ORDER BY numeric_id
                """;

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, playerId.toString());

            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    mobs.add(new MobEntry(
                            results.getInt("numeric_id"),
                            results.getString("minecraft_id"),
                            results.getString("name"),
                            results.getInt("amount")
                    ));
                }
            }
        } catch (SQLException e) {
            logError("Laden", e);
        }
        return mobs;
    }

    public void deleteMobData(UUID playerId, String minecraftId) {
        executeDelete(
                "DELETE FROM player_mobs WHERE player_uuid = ? AND minecraft_id = ?",
                playerId, minecraftId
        );
    }

    public void deleteAllMobData(UUID playerId) {
        executeDelete("DELETE FROM player_mobs WHERE player_uuid = ?", playerId);
    }

    private void executeDelete(String sql, UUID playerId, String... values) {
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, playerId.toString());
            for (int i = 0; i < values.length; i++) {
                statement.setString(i + 2, values[i]);
            }
            statement.executeUpdate();
        } catch (SQLException e) {
            logError("Löschen", e);
        }
    }

    private void logError(String action, SQLException e) {
        plugin.getLogger().severe("Mob-Daten: Fehler beim " + action + ": " + e.getMessage());
    }
}