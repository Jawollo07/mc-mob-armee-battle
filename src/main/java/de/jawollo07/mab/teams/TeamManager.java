
package de.jawollo07.mab.teams;

import java.sql.SQLException;

import de.jawollo07.mab.MobArmeeBattle;
import de.jawollo07.mab.storage.DatabaseManager;

public class TeamManager {

    private final MobArmeeBattle plugin;
    private final TeamDataManager teamDataManager;

    public TeamManager(MobArmeeBattle plugin) {
        this.plugin = plugin;

        DatabaseManager databaseManager = plugin.getDatabaseManager();
        this.teamDataManager = new TeamDataManager(plugin, databaseManager);
    }

    /**
     * Initialisiert das Team-System.
     */
    public void setup() throws SQLException {
        teamDataManager.setup();

        plugin.getLogger().info("Team-System erfolgreich initialisiert.");
    }

    /**
     * Erstellt ein neues Team.
     */
    public void createTeam(String name, String color) throws SQLException {
        if (teamDataManager.teamExists(name)) {
            throw new IllegalArgumentException(
                "Ein Team mit dem Namen '" + name + "' existiert bereits."
            );
        }

        teamDataManager.createTeam(name, color);

        plugin.getLogger().info(
            "Team '" + name + "' wurde erfolgreich erstellt."
        );
    }

    /**
     * Löscht ein Team.
     */
    public void deleteTeam(String name) throws SQLException {
        if (!teamDataManager.teamExists(name)) {
            throw new IllegalArgumentException(
                "Das Team '" + name + "' existiert nicht."
            );
        }

        teamDataManager.deleteTeam(name);

        plugin.getLogger().info(
            "Team '" + name + "' wurde gelöscht."
        );
    }

    /**
     * Fügt einen Spieler einem Team hinzu.
     */
    public void addPlayerToTeam(String playerUuid, String teamName) throws SQLException {
        teamDataManager.addPlayerToTeam(playerUuid, teamName);
    }

    /**
     * Entfernt einen Spieler aus einem Team.
     */
    public void removePlayerFromTeam(String playerUuid, String teamName) throws SQLException {
        teamDataManager.removePlayerFromTeam(playerUuid, teamName);
    }

    public TeamDataManager getTeamDataManager() {
        return teamDataManager;
    }
}
