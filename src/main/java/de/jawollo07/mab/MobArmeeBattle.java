package de.jawollo07.mab;

import org.bukkit.plugin.java.JavaPlugin;
import de.jawollo07.mab.managers.PluginManager;
import de.jawollo07.mab.listeners.PlayerListener;

public class MobArmeeBattle extends JavaPlugin {
    
    @Override
    public void onEnable() {
        
        // Initialize managers
        PluginManager.getInstance().initialize();
        
        // Register listeners
        getServer().getPluginManager().registerEvents(new PlayerListener(), this);
        
        getLogger().info(getDescription().getName() + " has been enabled!");
    }

    @Override
    public void onDisable() {
        getLogger().info(getDescription().getName() + " has been disabled!");
    }
    
}
