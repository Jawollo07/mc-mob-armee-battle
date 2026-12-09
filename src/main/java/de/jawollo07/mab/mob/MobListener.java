package de.jawollo07.mab.mob;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;

public final class MobListener implements Listener {
    private final MobManager mobManager;

    public MobListener(MobManager mobManager) {
        this.mobManager = mobManager;
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) {
            return;
        }

        mobManager.handleMobDeath(
                event.getEntity().getType().name(),
                killer.getUniqueId().toString()
        );
    }
}
