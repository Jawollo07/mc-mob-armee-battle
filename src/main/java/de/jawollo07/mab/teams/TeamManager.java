package de.jawollo07.mab.teams;

import de.jawollo07.mab.MobArmeeBattle;
import de.jawollo07.mab.storage.DatabaseManager;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Owns the in-memory team cache and keeps it synchronized with the database.
 * Public operations are synchronous; do not call them from the Minecraft main thread.
 */
public final class TeamManager {
    private final MobArmeeBattle plugin;
    private final TeamDataManager teamDataManager;
    private final Map<String, Team> teamsByName = new LinkedHashMap<>();
    private final Map<UUID, Team> teamsByPlayer = new HashMap<>();

    public TeamManager(MobArmeeBattle plugin) {
        this.plugin = plugin;
        DatabaseManager databaseManager = plugin.getDatabaseManager();
        this.teamDataManager = new TeamDataManager(plugin, databaseManager);
    }

    public synchronized void setup() throws SQLException {
        teamDataManager.setup();
        teamsByName.clear();
        teamsByPlayer.clear();

        for (Team team : teamDataManager.loadTeams()) {
            String key = key(team.getName());
            if (teamsByName.putIfAbsent(key, team) != null) {
                throw new SQLException("Doppelter Teamname in der Datenbank: " + team.getName());
            }

            for (UUID member : team.getMembers()) {
                Team previous = teamsByPlayer.putIfAbsent(member, team);
                if (previous != null) {
                    throw new SQLException("Spieler " + member + " ist mehreren Teams zugeordnet: "
                            + previous.getName() + " und " + team.getName());
                }
            }
        }

        plugin.getLogger().info("Team-System initialisiert: " + teamsByName.size() + " Teams geladen.");
    }

    public synchronized Team createTeam(String name, String color) throws SQLException {
        String key = key(name);
        if (teamsByName.containsKey(key)) {
            throw new IllegalArgumentException("Ein Team mit dem Namen '" + name + "' existiert bereits.");
        }

        Team team = teamDataManager.createTeam(name, color);
        teamsByName.put(key(team.getName()), team);
        plugin.getLogger().info("Team '" + team.getName() + "' wurde erstellt.");
        return team;
    }

    public synchronized void deleteTeam(String name) throws SQLException {
        Team team = requireTeam(name);
        if (!teamDataManager.deleteTeam(team.getName())) {
            throw new SQLException("Team '" + team.getName() + "' wurde in der Datenbank nicht gefunden.");
        }

        teamsByName.remove(key(team.getName()));
        for (UUID member : team.getMembers()) {
            teamsByPlayer.remove(member, team);
        }
        plugin.getLogger().info("Team '" + team.getName() + "' wurde gelöscht.");
    }

    public synchronized void addPlayerToTeam(UUID playerId, String teamName) throws SQLException {
        if (playerId == null) {
            throw new IllegalArgumentException("Spieler-UUID darf nicht NULL sein.");
        }

        Team team = requireTeam(teamName);
        Team currentTeam = teamsByPlayer.get(playerId);
        if (currentTeam != null) {
            if (currentTeam == team) {
                return;
            }
            throw new IllegalArgumentException("Spieler ist bereits Mitglied von '" + currentTeam.getName() + "'.");
        }

        teamDataManager.addPlayerToTeam(playerId, team.getName());
        team.addMember(playerId);
        teamsByPlayer.put(playerId, team);
    }

    public synchronized void removePlayerFromTeam(UUID playerId, String teamName) throws SQLException {
        if (playerId == null) {
            throw new IllegalArgumentException("Spieler-UUID darf nicht NULL sein.");
        }

        Team team = requireTeam(teamName);
        if (!team.hasMember(playerId)) {
            return;
        }

        teamDataManager.removePlayerFromTeam(playerId, team.getName());
        team.removeMember(playerId);
        teamsByPlayer.remove(playerId, team);
    }

    public synchronized Optional<Team> getTeamByName(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(teamsByName.get(key(name)));
    }

    public synchronized Optional<Team> getTeamByPlayer(UUID playerId) {
        return Optional.ofNullable(teamsByPlayer.get(playerId));
    }

    public synchronized List<Team> getTeams() {
        return List.copyOf(new ArrayList<>(teamsByName.values()));
    }

    private Team requireTeam(String name) {
        return getTeamByName(name).orElseThrow(
                () -> new IllegalArgumentException("Team '" + name + "' existiert nicht.")
        );
    }

    private String key(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Teamname darf nicht leer sein.");
        }
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
