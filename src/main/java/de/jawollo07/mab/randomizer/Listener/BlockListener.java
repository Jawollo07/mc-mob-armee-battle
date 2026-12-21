import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class BlockListener implements Listener {

    // Liste aller erlaubten Random-Items einmalig beim Start filtern (Performance!)
    private final List<Material> validDrops = List.of(Material.values()).stream()
            .filter(Material::isItem)
            .filter(mat -> !mat.isAir())
            // Optional: Kreativ-/Admin-Items ausschließen
            .filter(mat -> mat != Material.COMMAND_BLOCK
                    && mat != Material.BARRIER
                    && mat != Material.STRUCTURE_BLOCK
                    && mat != Material.BEDROCK)
            .toList();

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        // Block block = event.getBlock();
        // event.setDropItems(false);

        // Material randomMaterial = validDrops.get(
        // ThreadLocalRandom.current().nextInt(validDrops.size())
        // );

        // 3. Item exakt in der Mitte des abgebauten Blocks droppen
        // Location dropLocation = block.getLocation().add(0.5, 0.5, 0.5);
        // block.getWorld().dropItemNaturally(dropLocation, new
        // ItemStack(randomMaterial, 1));
    }
}
