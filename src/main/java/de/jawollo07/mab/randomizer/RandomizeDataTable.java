package de.jawollo07.mab.randomizer;

import java.util.*;
import java.util.stream.Collectors;

import org.bukkit.Registry;

import java.io.File;
import java.io.IOException;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import de.jawollo07.mab.MobArmeeBattle;

public class RandomizeDataTable {

    private final MobArmeeBattle plugin;
    private final File saveFile;
    private final ObjectMapper mapper;

    private Map<String, Set<String>> teamToItems;
    private final Map<String, Set<String>> itemsToTeams = new HashMap<>();

    public RandomizeDataTable(MobArmeeBattle plugin) {
        this.plugin = plugin;
        this.saveFile = new File(plugin.getDataFolder(), "randomized_data.json");
        this.mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
        this.teamToItems = load();
        rebuildReverseIndex();
    }

    /**
     * Lost alle erlaubten Items zufällig und gleichmäßig auf die übergebenen Teams
     * aus
     * und speichert das Ergebnis direkt als JSON.
     */
    public void randomize(List<String> teams, ForbiddenItems forbiddenManager) {
        if (teams == null || teams.isEmpty()) {
            throw new IllegalArgumentException("Es muss mindestens ein Team vorhanden sein.");
        }

        // Holt nur Items aus der Registry, bei denen isForbidden(mat) == false ist
        List<String> validItems = Registry.MATERIAL.stream()
                .filter(mat -> !forbiddenManager.isForbidden(mat))
                .map(mat -> mat.getKey().toString())
                .collect(Collectors.toCollection(ArrayList::new));

        Collections.shuffle(validItems);

        teamToItems.clear();
        itemsToTeams.clear();

        for (String team : teams) {
            teamToItems.put(team, new TreeSet<>());
        }

        for (int i = 0; i < validItems.size(); i++) {
            String item = validItems.get(i);
            String team = teams.get(i % teams.size());

            teamToItems.get(team).add(item);
            itemsToTeams.computeIfAbsent(item, k -> new HashSet<>()).add(team);
        }

        save();
    }

    /**
     * Gibt alle Teams zurück, denen dieses Item zugeordnet ist (nie null).
     */
    public Set<String> getTeamsForItem(String itemKey) {
        return Collections.unmodifiableSet(itemsToTeams.getOrDefault(itemKey, Collections.emptySet()));
    }

    /**
     * Prüft direkt, ob ein bestimmtes Team dieses Item besitzt.
     */
    public boolean hasTeamItem(String team, String itemKey) {
        return teamToItems.getOrDefault(team, Collections.emptySet()).contains(itemKey);
    }

    /**
     * Gibt alle Items eines Teams zurück (nie null).
     */
    public Set<String> getItemsForTeam(String team) {
        return Collections.unmodifiableSet(teamToItems.getOrDefault(team, Collections.emptySet()));
    }

    /**
     * Speichert teamToItems in randomized_data.json.
     */
    public void save() {
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            mapper.writeValue(saveFile, teamToItems);
        } catch (IOException e) {
            plugin.getLogger().severe("Konnte randomized_data.json nicht speichern: " + e.getMessage());
        }
    }

    /**
     * Lädt die Daten aus randomized_data.json, falls die Datei existiert.
     */
    public Map<String, Set<String>> load() {
        if (!saveFile.exists()) {
            return new LinkedHashMap<>();
        }
        try {
            return mapper.readValue(saveFile, new TypeReference<LinkedHashMap<String, Set<String>>>() {
            });
        } catch (IOException e) {
            plugin.getLogger().severe("Konnte randomized_data.json nicht laden: " + e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    /**
     * Baut die Rückwärts-Map (Item -> Teams) nach dem Laden der JSON neu auf.
     */
    private void rebuildReverseIndex() {
        itemsToTeams.clear();
        for (Map.Entry<String, Set<String>> entry : teamToItems.entrySet()) {
            String team = entry.getKey();
            for (String item : entry.getValue()) {
                itemsToTeams.computeIfAbsent(item, k -> new HashSet<>()).add(team);
            }
        }
    }
}
