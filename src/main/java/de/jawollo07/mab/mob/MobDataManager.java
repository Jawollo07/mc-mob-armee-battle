package de.jawollo07.mab.mob;

import de.jawollo07.mab.MobArmeeBattle;
import de.jawollo07.mab.storage.DatabaseManager;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Handles persistent mob statistics.
 *
 * Writes are serialized on a dedicated worker so a slow database never blocks
 * the Minecraft server thread. Reads can be requested asynchronously as well.
 */
public final class MobDataManager implements AutoCloseable {
    private static final int CURRENT_SCHEMA_VERSION = 3;

    private final MobArmeeBattle plugin;
    private final DatabaseManager databaseManager;
    private final ExecutorService databaseExecutor;

    public MobDataManager(MobArmeeBattle plugin, DatabaseManager databaseManager) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager");
        this.databaseExecutor = new ThreadPoolExecutor(
                1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(10_000),
                task -> {
                    Thread thread = new Thread(task, "MobArmeeBattle-Database-Worker");
                    thread.setDaemon(true);
                    return thread;
                },
                new ThreadPoolExecutor.AbortPolicy()
        );
    }

    /**
     * Runs the small, versioned schema migration during plugin startup.
     */
    public void setup() {
        try (Connection connection = databaseManager.getConnection()) {
            connection.setAutoCommit(false);
            try {
                execute(connection, """
                        CREATE TABLE IF NOT EXISTS mab_schema_version (
                            version INT NOT NULL PRIMARY KEY,
                            applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                        )
                        """);

                int version = readSchemaVersion(connection);
                if (version > CURRENT_SCHEMA_VERSION) {
                    throw new SQLException("Datenbankschema-Version " + version
                            + " ist neuer als diese Plugin-Version (" + CURRENT_SCHEMA_VERSION + ").");
                }
                if (version < 1) {
                    execute(connection, """
                            CREATE TABLE IF NOT EXISTS player_mobs (
                                player_uuid VARCHAR(36) NOT NULL,
                                numeric_id INT NOT NULL,
                                minecraft_id VARCHAR(64) NOT NULL,
                                name VARCHAR(64) NOT NULL,
                                amount BIGINT NOT NULL DEFAULT 0,
                                PRIMARY KEY (player_uuid, minecraft_id)
                            )
                            """);
                    recordSchemaVersion(connection, 1);
                    version = 1;
                }

                if (version < 2) {
                    ensurePlayerNumericIndex(connection);
                    recordSchemaVersion(connection, 2);
                    version = 2;
                }

                if (version < 3) {
                    execute(connection, "ALTER TABLE player_mobs MODIFY amount BIGINT NOT NULL DEFAULT 0");
                    recordSchemaVersion(connection, 3);
                }

                connection.commit();
                plugin.getLogger().info("Datenbankschema ist aktuell (Version "
                        + CURRENT_SCHEMA_VERSION + ").");
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Datenbankschema konnte nicht initialisiert werden.", exception);
        }
    }

    private int readSchemaVersion(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COALESCE(MAX(version), 0) FROM mab_schema_version");
             ResultSet result = statement.executeQuery()) {
            return result.next() ? result.getInt(1) : 0;
        }
    }

    private void recordSchemaVersion(Connection connection, int version) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO mab_schema_version (version) VALUES (?)")) {
            statement.setInt(1, version);
            statement.executeUpdate();
        }
    }

    private void ensurePlayerNumericIndex(Connection connection) throws SQLException {
        DatabaseMetaData metadata = connection.getMetaData();
        try (ResultSet indexes = metadata.getIndexInfo(connection.getCatalog(), null, "player_mobs", false, false)) {
            while (indexes.next()) {
                if ("idx_player_mobs_player_numeric".equalsIgnoreCase(indexes.getString("INDEX_NAME"))) {
                    return;
                }
            }
        }
        execute(connection, "CREATE INDEX idx_player_mobs_player_numeric ON player_mobs (player_uuid, numeric_id)");
    }

    private void execute(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.executeUpdate();
        }
    }

    /**
     * Queues a kill increment. The returned future completes after the database
     * confirms the write, allowing callers to observe failures if needed.
     */
    public CompletableFuture<Void> saveMobDataAsync(UUID playerId, String minecraftId) {
        Objects.requireNonNull(playerId, "playerId");
        String normalizedId = MobTypes.normalize(minecraftId);
        if (!MobTypes.contains(normalizedId)) {
            return CompletableFuture.completedFuture(null);
        }

        return submit(() -> {
            String sql = """
                    INSERT INTO player_mobs (player_uuid, numeric_id, minecraft_id, name, amount)
                    VALUES (?, ?, ?, ?, 1)
                    ON DUPLICATE KEY UPDATE
                        numeric_id = VALUES(numeric_id),
                        name = VALUES(name),
                        amount = amount + 1
                    """;
            try (Connection connection = databaseManager.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, playerId.toString());
                statement.setInt(2, MobTypes.numericId(normalizedId));
                statement.setString(3, normalizedId);
                statement.setString(4, MobTypes.displayName(normalizedId));
                statement.executeUpdate();
            }
        });
    }

    /**
     * Asynchronous read API. Prefer this from commands, GUIs and event handlers.
     */
    public CompletableFuture<List<MobEntry>> loadMobDataAsync(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return submit(() -> loadMobDataNow(playerId));
    }

    private List<MobEntry> loadMobDataNow(UUID playerId) throws SQLException {
        List<MobEntry> mobs = new ArrayList<>();
        String sql = """
                SELECT numeric_id, minecraft_id, name, amount
                FROM player_mobs
                WHERE player_uuid = ?
                ORDER BY numeric_id, minecraft_id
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
                            results.getLong("amount")
                    ));
                }
            }
        }
        return List.copyOf(mobs);
    }

    public CompletableFuture<Void> deleteMobDataAsync(UUID playerId, String minecraftId) {
        Objects.requireNonNull(playerId, "playerId");
        String normalizedId = MobTypes.normalize(minecraftId);
        return submit(() -> executeUpdate(
                "DELETE FROM player_mobs WHERE player_uuid = ? AND minecraft_id = ?",
                playerId, normalizedId));
    }

    public CompletableFuture<Void> deleteAllMobDataAsync(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return submit(() -> executeUpdate(
                "DELETE FROM player_mobs WHERE player_uuid = ?",
                playerId, null));
    }

    /** Compatibility wrappers retain ordering with queued writes. */
    public void deleteMobData(UUID playerId, String minecraftId) {
        deleteMobDataAsync(playerId, minecraftId);
    }

    public void deleteAllMobData(UUID playerId) {
        deleteAllMobDataAsync(playerId);
    }

    private void executeUpdate(String sql, UUID playerId, String value) throws SQLException {
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, playerId.toString());
            if (value != null) {
                statement.setString(2, value);
            }
            statement.executeUpdate();
        }
    }

    private CompletableFuture<Void> submit(SqlTask task) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        try {
            databaseExecutor.execute(() -> {
                try {
                    task.run();
                    future.complete(null);
                } catch (Exception exception) {
                    plugin.getLogger().severe("Datenbankoperation fehlgeschlagen: " + exception.getMessage());
                    future.completeExceptionally(exception);
                }
            });
        } catch (RuntimeException exception) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE,
                    "Datenbankwarteschlange konnte keine Operation annehmen.", exception);
            future.completeExceptionally(exception);
        }
        return future;
    }

    private <T> CompletableFuture<T> submit(SqlSupplier<T> task) {
        CompletableFuture<T> future = new CompletableFuture<>();
        try {
            databaseExecutor.execute(() -> {
                try {
                    future.complete(task.get());
                } catch (Exception exception) {
                    plugin.getLogger().severe("Datenbankoperation fehlgeschlagen: " + exception.getMessage());
                    future.completeExceptionally(exception);
                }
            });
        } catch (RuntimeException exception) {
            future.completeExceptionally(exception);
        }
        return future;
    }

    @Override
    public void close() {
        databaseExecutor.shutdown();
        try {
            if (!databaseExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                plugin.getLogger().warning("Datenbankwarteschlange benötigt länger als 10 Sekunden; warte auf Abschluss.");
                databaseExecutor.shutdownNow();
                if (!databaseExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    plugin.getLogger().severe("Datenbankworker konnte nicht sauber beendet werden.");
                }
            }
        } catch (InterruptedException exception) {
            databaseExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    @FunctionalInterface
    private interface SqlTask {
        void run() throws Exception;
    }

    @FunctionalInterface
    private interface SqlSupplier<T> {
        T get() throws Exception;
    }
}
