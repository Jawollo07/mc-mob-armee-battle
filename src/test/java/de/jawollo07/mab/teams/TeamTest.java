package de.jawollo07.mab.teams;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TeamTest {
    @Test
    void storesNumericDatabaseIdAndMembers() {
        UUID playerId = UUID.randomUUID();
        Team team = new Team(42L, "red", "RED", Set.of(playerId));

        assertEquals(42L, team.getId());
        assertTrue(team.hasMember(playerId));
        assertEquals(1, team.getMemberCount());
    }

    @Test
    void exposesMembersAsAnUnmodifiableSet() {
        Team team = new Team(1L, "blue", "BLUE");

        assertThrows(UnsupportedOperationException.class,
                () -> team.getMembers().add(UUID.randomUUID()));
    }

    @Test
    void rejectsInvalidDatabaseIds() {
        assertThrows(IllegalArgumentException.class, () -> new Team(0L, "red", "RED"));
    }
}
