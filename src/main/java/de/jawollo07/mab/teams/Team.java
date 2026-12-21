package de.jawollo07.mab.teams;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * In-memory representation of a persisted team.
 * The numeric ID matches the BIGINT UNSIGNED primary key in the database.
 */
public final class Team {
    private final long id;
    private final String name;
    private final String color;
    private final Set<UUID> members = new LinkedHashSet<>();

    public Team(long id, String name, String color) {
        this(id, name, color, Set.of());
    }

    public Team(long id, String name, String color, Collection<UUID> members) {
        if (id <= 0) {
            throw new IllegalArgumentException("Team ID must be positive.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Team name must not be blank.");
        }
        if (color == null || color.isBlank()) {
            throw new IllegalArgumentException("Team color must not be blank.");
        }

        this.id = id;
        this.name = name;
        this.color = color;
        for (UUID member : Objects.requireNonNull(members, "members")) {
            this.members.add(Objects.requireNonNull(member, "member"));
        }
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getColor() {
        return color;
    }

    public Set<UUID> getMembers() {
        return Collections.unmodifiableSet(members);
    }

    public int getMemberCount() {
        return members.size();
    }

    public boolean hasMember(UUID playerId) {
        return members.contains(Objects.requireNonNull(playerId, "playerId"));
    }

    boolean addMember(UUID playerId) {
        return members.add(Objects.requireNonNull(playerId, "playerId"));
    }

    boolean removeMember(UUID playerId) {
        return members.remove(Objects.requireNonNull(playerId, "playerId"));
    }
}
