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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Owns the in-memory team cache and keeps it synchronized with the database.
 * Use the asynchronous methods from Bukkit's main thread.
 */
public final class TeamManager implements AutoCloseable {
    private final MobArmeeBattle plugin;
    private final TeamDataManager teamDataManager;
    private final Map<String, Team> teamsByName = new LinkedHashMap<>();
    private final Map<UUID, Team> teamsByPlayer = new HashMap<>();
    private final Set<CompletableFuture<?>> pendingOperations = ConcurrentHashMap.newKeySet();
    private final ThreadPoolExecutor databaseExecutor;

    public TeamManager(MobArmeeBattle plugin) {
        this.plugin = plugin;
        DatabaseManager databaseManager = plugin.getDatabaseManager();
        this.teamDataManager = new TeamDataManager(plugin, databaseManager);
        this.databaseExecutor = new ThreadPoolExecutor(
                1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(1_000),
                task -> {
                    Thread thread = new Thread(task, "MobArmeeBattle-Team-Database");
                    thread.setDaemon(true);
                    return thread;
                },
                new ThreadPoolExecutor.AbortPolicy()
        );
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

    public CompletableFuture<Team> createTeamAsync(String name, String color) {
        return submit(() -> createTeam(name, color));
    }

    public CompletableFuture<Void> deleteTeamAsync(String name) {
        return submit(() -> {
            deleteTeam(name);
            return null;
        });
    }

    public CompletableFuture<Void> addPlayerToTeamAsync(UUID playerId, String teamName) {
        return submit(() -> {
            addPlayerToTeam(playerId, teamName);
            return null;
        });
    }

    public CompletableFuture<Void> removePlayerFromTeamAsync(UUID playerId, String teamName) {
        return submit(() -> {
            removePlayerFromTeam(playerId, teamName);
            return null;
        });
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

    private <T> CompletableFuture<T> submit(SqlSupplier<T> operation) {
        CompletableFuture<T> future = new CompletableFuture<>();
        pendingOperations.add(future);

        try {
            databaseExecutor.execute(() -> {
                try {
                    future.complete(operation.get());
                } catch (Exception exception) {
                    future.completeExceptionally(exception);
                } finally {
                    pendingOperations.remove(future);
                }
            });
        } catch (RejectedExecutionException exception) {
            pendingOperations.remove(future);
            future.completeExceptionally(exception);
        }

        return future;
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

    @Override
    public void close() {
        databaseExecutor.shutdown();
        try {
            if (!databaseExecutor.awaitTermination(15, TimeUnit.SECONDS)) {
                plugin.getLogger().warning("Team-Datenbankwarteschlange wird beim Shutdown abgebrochen.");
                databaseExecutor.shutdownNow();
                CancellationException cancellation =
                        new CancellationException("Plugin wird beendet; Teamoperation wurde abgebrochen.");
                pendingOperations.forEach(future -> future.completeExceptionally(cancellation));
                if (!databaseExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    plugin.getLogger().severe("Team-Datenbankworker konnte nicht sauber beendet werden.");
                }
            }
        } catch (InterruptedException exception) {
            databaseExecutor.shutdownNow();
            pendingOperations.forEach(future -> future.completeExceptionally(
                    new CancellationException("Plugin-Shutdown wurde unterbrochen.")));
            Thread.currentThread().interrupt();
        }
    }

    @FunctionalInterface
    private interface SqlSupplier<T> {
        T get() throws Exception;
    }
}
