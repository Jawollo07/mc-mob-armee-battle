package de.jawollo07.mab.mob;

import de.jawollo07.mab.storage.DatabaseManager;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class MobManager {
    private final MobDataManager mobDataManager;

    public MobManager(MobArmeeBattle plugin, DatabaseManager databaseManager) {
        this.mobDataManager = new MobDataManager(plugin, databaseManager);
    }

    public void setup() {
        mobDataManager.setup();
    }

    public void handleMobDeath(String entityType, UUID playerId) {
        String minecraftId = MobTypes.normalize(entityType);
        if (!MobTypes.contains(minecraftId)) {
            return;
        }

        mobDataManager.saveMobDataAsync(playerId, minecraftId);
    }

    public CompletableFuture<List<MobEntry>> getMobDataAsync(UUID playerId) {
        return mobDataManager.loadMobDataAsync(playerId);
    }

    /**
     * @deprecated Use getMobDataAsync to avoid blocking the server thread.
     */
    @Deprecated
    public List<MobEntry> getMobData(UUID playerId) {
        return mobDataManager.loadMobData(playerId);
    }

    public CompletableFuture<Void> deleteMobDataAsync(UUID playerId, String minecraftId) {
        return mobDataManager.deleteMobDataAsync(playerId, minecraftId);
    }

    public CompletableFuture<Void> deleteAllMobDataAsync(UUID playerId) {
        return mobDataManager.deleteAllMobDataAsync(playerId);
    }

    public void close() {
        mobDataManager.close();
    }
}
