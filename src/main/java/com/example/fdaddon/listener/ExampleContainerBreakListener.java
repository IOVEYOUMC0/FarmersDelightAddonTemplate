package com.example.fdaddon.listener;

import com.example.fdaddon.ExampleContainerBehavior;
import com.example.fdaddon.ExampleContainerController;
import com.example.fdaddon.FDAddonTemplate;
import com.example.fdaddon.util.AddonLang;
import com.huidu.farmersdelight.api.compat.ce.CraftEngineBlockAccess;
import com.huidu.farmersdelight.api.util.ProtectionCompat;
import net.momirealms.craftengine.bukkit.api.event.CustomBlockBreakEvent;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Check the container's own protection flag before spawning anything. CraftEngine propagates cancellation
 * of this event back to the player break, keeping the undelivered slots in place.
 */
public final class ExampleContainerBreakListener implements Listener {

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onContainerBreak(CustomBlockBreakEvent event) {
        ImmutableBlockState state = event.blockState();
        if (state == null || state.isEmpty()
                || state.behavior().getFirst(ExampleContainerBehavior.class) == null) {
            return;
        }
        Block block = event.bukkitBlock();
        var player = event.getPlayer();
        try {
            if (!Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(block.getLocation())
                    || !ProtectionCompat.canBreak(player, block, FDAddonTemplate.CONTAINER_FLAG)) {
                event.setCancelled(true);
                return;
            }
            BlockEntityController controller = CraftEngineBlockAccess.blockEntityController(
                    block.getWorld(), block.getX(), block.getY(), block.getZ());
            ExampleContainerController container = controller == null ? null
                    : controller.get(ExampleContainerController.class, 0);
            if (container == null || !container.dropContents()) {
                event.setCancelled(true);
                player.sendMessage(AddonLang.get("fdaddon.example_container_drop_refused"));
            }
        } catch (RuntimeException | LinkageError failure) {
            event.setCancelled(true);
            throw failure;
        }
    }
}
