package de.jawollo07.mab.mob;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MobTypesTest {
    @Test
    void normalizesNamespacedAndUnnamespacedIds() {
        assertEquals("minecraft:bat", MobTypes.normalize("BAT"));
        assertEquals("minecraft:bat", MobTypes.normalize("minecraft:bat"));
    }

    @Test
    void recognizesOnlyRegisteredMobTypes() {
        assertTrue(MobTypes.contains("bat"));
        assertFalse(MobTypes.contains("minecraft:dragon"));
    }

    @Test
    void returnsStableNumericIds() {
        assertEquals(1, MobTypes.numericId("bat"));
        assertEquals(2, MobTypes.numericId("bee"));
        assertEquals(3, MobTypes.numericId("creeper"));
    }
}
