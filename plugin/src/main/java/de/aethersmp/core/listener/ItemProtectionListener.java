package de.aethersmp.core.listener;

import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.item.AetherItemType;
import de.aethersmp.core.item.ItemManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Iterator;
import java.util.Optional;

/**
 * Schützt eigene Aether-Items und Artefakte vor Crafting-Missbrauch, Amboss-Manipulation,
 * Fälschungen sowie unbefugtem Weitergeben von seelengebundenen Artefakten.
 */
public final class ItemProtectionListener implements Listener {

    private final ConfigManager configManager;
    private final ItemManager itemManager;

    public ItemProtectionListener(ConfigManager configManager, ItemManager itemManager) {
        this.configManager = configManager;
        this.itemManager = itemManager;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (itemManager.identifyItem(item).isPresent()) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        for (ItemStack item : event.getInventory().getContents()) {
            if (itemManager.identifyItem(item).isPresent()) {
                event.setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareGrindstone(PrepareGrindstoneEvent event) {
        for (ItemStack item : event.getInventory().getContents()) {
            if (itemManager.identifyItem(item).isPresent()) {
                event.setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareSmithing(PrepareSmithingEvent event) {
        for (ItemStack item : event.getInventory().getContents()) {
            if (itemManager.identifyItem(item).isPresent()) {
                event.setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrop(PlayerDropItemEvent event) {
        ItemStack dropped = event.getItemDrop().getItemStack();
        Optional<AetherItemType> typeOpt = itemManager.identifyItem(dropped);
        if (typeOpt.isPresent() && typeOpt.get().isArtifactItem()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeathDrops(PlayerDeathEvent event) {
        Iterator<ItemStack> it = event.getDrops().iterator();
        while (it.hasNext()) {
            ItemStack item = it.next();
            Optional<AetherItemType> typeOpt = itemManager.identifyItem(item);
            if (typeOpt.isPresent() && typeOpt.get().isArtifactItem()) {
                it.remove();
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        ItemStack stack = event.getItem().getItemStack();
        if (itemManager.isForgedAetherItem(stack)) {
            event.setCancelled(true);
            event.getItem().remove();
            if (event.getEntity() instanceof Player player) {
                configManager.send(player, "item.forged-removed");
            }
            return;
        }
        if (event.getEntity() instanceof Player player) {
            Optional<AetherItemType> typeOpt = itemManager.identifyItem(stack);
            if (typeOpt.isPresent() && typeOpt.get().isArtifactItem() && !itemManager.isOwnArtifact(player, stack)) {
                event.setCancelled(true);
                event.getItem().remove();
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClickForgedCheck(InventoryClickEvent event) {
        ItemStack current = event.getCurrentItem();
        if (itemManager.isForgedAetherItem(current)) {
            event.setCurrentItem(null);
            if (event.getWhoClicked() instanceof Player player) {
                configManager.send(player, "item.forged-removed");
            }
        }
    }
}
