package de.jawollo07.mab;

import de.jawollo07.mab.mob.MobListener;
import de.jawollo07.mab.mob.MobManager;
import de.jawollo07.mab.storage.DatabaseManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class MobArmeeBattle extends JavaPlugin {
    private DatabaseManager databaseManager;
    private MobManager mobManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        try {
            databaseManager = new DatabaseManager(this);
            databaseManager.connect();

            mobManager = new MobManager();
            mobManager.setup();

            getServer().getPluginManager().registerEvents(new MobListener(mobManager), this);
            getLogger().info("MobArmeeBattle aktiviert.");
        } catch (Exception e) {
            getLogger().severe("Initialisierung fehlgeschlagen: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        if (databaseManager != null) {
            databaseManager.close();
        }
    }

    public static MobArmeeBattle getInstance() {
        return JavaPlugin.getPlugin(MobArmeeBattle.class);
    }

    public static DatabaseManager getDatabaseManager() {
        return getInstance().databaseManager;
    }
}