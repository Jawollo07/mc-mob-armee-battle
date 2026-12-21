package de.jawollo07.mab.randomizer;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.bukkit.Material;
import org.bukkit.Registry;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import de.jawollo07.mab.MobArmeeBattle;

public class ForbiddenItems {
    private final MobArmeeBattle plugin;

    public ForbiddenItems(MobArmeeBattle plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder().getAbsoluteFile(), "forbidden_items.json");
        this.mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
        loadFile();
    }

    private final File file;
    private final ObjectMapper mapper;
    private Data data;

    public static class Data {
        public boolean excludeSpawnEggs = true;
        public Set<String> items = new TreeSet<>();
    }

    public void loadFile() {
        if (!file.exists()) {
            this.data = createDefaultData();
            saveFile();
            return;
        }
        try {
            this.data = mapper.readValue(file, Data.class);
            this.data.items = new TreeSet<>(this.data.items);
        } catch (IOException e) {
            plugin.getLogger().severe("Fehler beim Laden der Verbotenen Items Liste: " + e);
        }
    }

    public void saveFile() {
        try {
            mapper.writeValue(file, data);
        } catch (IOException e) {
            plugin.getLogger().severe("Fehler beim Speichern der Verbotenen Items Liste: " + e);
        }
    }

    public boolean addItem(Material mat) {
        if (mat == null || !mat.isItem())
            return false;
        if (data.items.add(mat.getKey().toString())) {
            saveFile();
            return true;
        }
        return false;
    }

    public boolean removeItem(Material mat) {
        if (mat == null)
            return false;
        if (data.items.remove(mat.getKey().toString())) {
            saveFile();
            return true;
        }
        return false;
    }

    public boolean isForbidden(Material mat) {
        if (mat == null || !mat.isItem())
            return true;
        if (data.excludeSpawnEggs && mat.name().endsWith("_SPAWN_EGG"))
            return true;
        return data.items.contains(mat.getKey().toString());
    }

    public List<String> getAllowedItems() {
        return Registry.MATERIAL.stream()
                .filter(m -> !isForbidden(m))
                .map(m -> m.getKey().toString())
                .toList();
    }

    public Set<String> listForbiddenItems() {
        return Collections.unmodifiableSet(data.items);
    }

    private Data createDefaultData() {
        Data standard = new Data();
        List<Material> defaults = List.of(
                Material.AIR, Material.BEDROCK, Material.BARRIER, Material.COMMAND_BLOCK,
                Material.CHAIN_COMMAND_BLOCK, Material.REPEATING_COMMAND_BLOCK,
                Material.COMMAND_BLOCK_MINECART, Material.STRUCTURE_BLOCK, Material.STRUCTURE_VOID,
                Material.JIGSAW, Material.LIGHT, Material.DEBUG_STICK, Material.KNOWLEDGE_BOOK,
                Material.SPAWNER, Material.TRIAL_SPAWNER, Material.VAULT, Material.END_PORTAL_FRAME,
                Material.REINFORCED_DEEPSLATE, Material.BUDDING_AMETHYST, Material.PETRIFIED_OAK_SLAB);
        for (Material m : defaults) {
            standard.items.add(m.getKey().toString());
        }
        return standard;
    }
}
