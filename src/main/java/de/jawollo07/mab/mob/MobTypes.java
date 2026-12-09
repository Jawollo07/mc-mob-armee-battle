package de.jawollo07.mab.mob;

import java.util.Arrays;
import java.util.List;

public final class MobTypes {
    public static final List<String> MOB_TYPES = List.of(
            "minecraft:bat",
            "minecraft:bee"
    );

    private MobTypes() {}

    public static boolean contains(String minecraftId) {
        return MOB_TYPES.contains(minecraftId.toLowerCase());
    }

    public static int numericId(String minecraftId) {
        int index = MOB_TYPES.indexOf(minecraftId.toLowerCase());
        return index < 0 ? -1 : index + 1;
    }
}
