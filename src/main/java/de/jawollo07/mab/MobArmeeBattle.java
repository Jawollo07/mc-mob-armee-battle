package de.jawollo07.mab;

import de.jawollo07.mab.mob.MobListener;
import de.jawollo07.mab.mob.MobManager;
import de.jawollo07.mab.storage.DatabaseManager;
import de.jawollo07.mab.teams.TeamManager;
import de.jawollo07.mab.utils.Broadcaster;
import org.bukkit.plugin.java.JavaPlugin;

public final class MobArmeeBattle extends JavaPlugin {
    private DatabaseManager databaseManager;
    private MobManager mobManager;
    private TeamManager teamManager;
    private CommandManager commandManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        try {
            databaseManager = new DatabaseManager(this);
            databaseManager.connect();

            mobManager = new MobManager(this, databaseManager);
            mobManager.setup();
            Broadcaster.init(this);

            teamManager = new TeamManager(this);
            teamManager.setup();

            commandManager = new CommandManager(this);
            commandManager.createCommands("mobarmeebattle", "mab");

            getServer().getPluginManager().registerEvents(new MobListener(mobManager), this);
            getLogger().info("MobArmeeBattle aktiviert.");
        } catch (Exception exception) {
            getLogger().severe("Initialisierung fehlgeschlagen: " + exception.getMessage());
            getLogger().log(java.util.logging.Level.SEVERE, "Details zur Initialisierung:", exception);
            if (teamManager != null) {
                teamManager.close();
            }
            if (mobManager != null) {
                mobManager.close();
            }
            if (databaseManager != null) {
                databaseManager.close();
            }
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        // Stop application workers before closing the shared connection pool.
        if (teamManager != null) {
            teamManager.close();
        }
        if (mobManager != null) {
            mobManager.close();
        }
        if (databaseManager != null) {
            databaseManager.close();
        }
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public TeamManager getTeamManager() {
        return teamManager;
    }
}
