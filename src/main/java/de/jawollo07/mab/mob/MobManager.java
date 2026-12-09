package de.jawollo07.mab.mob;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import de.jawollo07.mab.MobArmeeBattle;

public final class MobManager {
    private final MobArmeeBattle plugin = MobArmeeBattle.getInstance();
    private final MobDataManager mobDataManager = new MobDataManager();
    
    public void setup() {
        mobDataManager.setup();
    }

    public void handleMobDeath(String entityType, String playerUUID) {
        if (entityType == null || playerUUID == null || playerUUID.isBlank()) return;

        UUID playerId;
        try {
            playerId = UUID.fromString(playerUUID);
        } catch (IllegalArgumentException e) {
            return;
        }

        String minecraftId = entityType.toLowerCase(Locale.ROOT);
        if (!minecraftId.contains(":")) {
            minecraftId = "minecraft:" + minecraftId;
        }

        if (MobTypes.contains(minecraftId)) {
            mobDataManager.saveMobData(playerId, minecraftId);
            plugin.getLogger().info("Saved mob data for player " + playerId + " and mob " + minecraftId);
        }
    }

    public List<MobEntry> getMobData(UUID playerId) {
        return mobDataManager.loadMobData(playerId);
    }

    public void deleteMobData(UUID playerId, String minecraftId) {
        mobDataManager.deleteMobData(playerId, minecraftId);
    }

    public void deleteAllMobData(UUID playerId) {
        mobDataManager.deleteAllMobData(playerId);
    }
}
