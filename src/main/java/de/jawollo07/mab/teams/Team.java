package de.jawollo07.mab.teams;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class Team {
    private final UUID id;
    private final String name;
    private final String color;
    private final Set<UUID> members = new LinkedHashSet<>();

    public Team(UUID id, String name, String color) {
        this.id = Objects.requireNonNull(id, "id");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Team name must not be blank");
        if (color == null || color.isBlank()) throw new IllegalArgumentException("Team color must not be blank");
        this.name = name;
        this.color = color;
    }

    public UUID getId() { 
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
        return members.contains(playerId); 
    }

    boolean addMember(UUID playerId) {
        return members.add(Objects.requireNonNull(playerId, "playerId"));
    }

    boolean removeMember(UUID playerId) {
        return members.remove(playerId);
    }
}
