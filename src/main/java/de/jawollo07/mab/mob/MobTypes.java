package de.jawollo07.mab.mob;

import java.util.Locale;
import java.util.Map;

/**
 * Canonical registry for mobs supported by the battle/statistics system.
 * Numeric IDs are explicit and therefore do not change when entries are reordered.
 */
public final class MobTypes {
    private static final Map<String, MobDefinition> MOB_TYPES = Map.of(
            "minecraft:bat", new MobDefinition(1, "Fledermaus"),
            "minecraft:bee", new MobDefinition(2, "Biene"),
            "minecraft:creeper", new MobDefinition(3, "Creeper")
    );

    private MobTypes() {
    }

    public static String normalize(String minecraftId) {
        if (minecraftId == null || minecraftId.isBlank()) {
            return "";
        }
        String normalized = minecraftId.trim().toLowerCase(Locale.ROOT);
        return normalized.contains(":") ? normalized : "minecraft:" + normalized;
    }

    public static boolean contains(String minecraftId) {
        return MOB_TYPES.containsKey(normalize(minecraftId));
    }

    public static int numericId(String minecraftId) {
        MobDefinition definition = MOB_TYPES.get(normalize(minecraftId));
        return definition == null ? -1 : definition.numericId();
    }

    public static String displayName(String minecraftId) {
        MobDefinition definition = MOB_TYPES.get(normalize(minecraftId));
        return definition == null ? normalize(minecraftId) : definition.displayName();
    }

    private record MobDefinition(int numericId, String displayName) {
    }
}
