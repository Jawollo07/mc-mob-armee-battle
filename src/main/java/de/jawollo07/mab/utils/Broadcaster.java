package de.jawollo07.mab.utils;

import de.jawollo07.mab.MobArmeeBattle;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;

public class Broadcaster {

    private static MobArmeeBattle plugin;

    public static void init(MobArmeeBattle plugin) {
        Broadcaster.plugin = plugin;
    }

    // 1. An ALLE Spieler senden (mit optionalen Platzhaltern)
    public static void broadcast(String key, String... placeholders) {
        sendInternal(key, null, placeholders);
    }

    // 2. Nur an eine bestimmte LuckPerms-Gruppe senden (z. B. "admin", "mod", "vip")
    public static void broadcastToGroup(String key, String luckPermsGroup, String... placeholders) {
        sendInternal(key, "group." + luckPermsGroup.toLowerCase(), placeholders);
    }

    private static void sendInternal(String keyOrMessage, String permission, String... placeholders) {
        if (plugin == null) return;

        // 1. Versuche, den Text aus der config.yml zu laden
        String rawMessage = plugin.getConfig().getString("messages." + keyOrMessage);

        // 2. Falls nichts in der Config steht, nutze den übergebenen String direkt als Nachricht
        if (rawMessage == null) {
            rawMessage = keyOrMessage;
        }

        if (rawMessage.isEmpty()) return;

        // Platzhalter ersetzen
        for (int i = 0; i < placeholders.length - 1; i += 2) {
            rawMessage = rawMessage.replace(placeholders[i], placeholders[i + 1]);
        }

        for (String line : rawMessage.split("\n")) {
            Component component = LegacyComponentSerializer.legacyAmpersand().deserialize(line);

            if (permission != null) {
                Bukkit.broadcast(component, permission);
            } else {
                Bukkit.broadcast(component);
            }
        }
    }

}