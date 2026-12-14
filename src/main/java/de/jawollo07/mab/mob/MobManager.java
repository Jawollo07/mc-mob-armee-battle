package de.jawollo07.mab.mob;

import de.jawollo07.mab.MobArmeeBattle;
import de.jawollo07.mab.storage.DatabaseManager;
import de.jawollo07.mab.utils.Broadcaster;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class MobManager {
    private final MobDataManager mobDataManager;
    private final MobArmeeBattle plugin;

    public MobManager(MobArmeeBattle plugin, DatabaseManager databaseManager) {
        this.mobDataManager = new MobDataManager(plugin, databaseManager);
        this.plugin = plugin;
    }

    public void setup() {
        mobDataManager.setup();
    }

    public void handleMobDeath(String entityType, UUID playerId) {
        String minecraftId = MobTypes.normalize(entityType);
        if (!MobTypes.contains(minecraftId)) {
            return;
        }
        String mobName = MobTypes.displayName(minecraftId);
        plugin.getLogger().info("Ein Mob wurde getötet: " + mobName);
        Broadcaster.broadcast("mob-killed", "%mob_name%", mobName);
        mobDataManager.saveMobDataAsync(playerId, minecraftId);
    }

    public CompletableFuture<List<MobEntry>> getMobDataAsync(UUID playerId) {
        return mobDataManager.loadMobDataAsync(playerId);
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
