package de.aethersmp.core.listener;

import de.aethersmp.core.gui.AetherMenuHolder;
import de.aethersmp.core.gui.GuiManager;
import de.aethersmp.core.item.ItemManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Schützt alle AetherSMP-GUIs gegen Item-Duplizierung, Shift-Klicks,
 * Hotbar-Swaps, Doppelklicks und Drag-and-Drop.
 */
public final class GuiListener implements Listener {

    private final GuiManager guiManager;
    private final ItemManager itemManager;

    public GuiListener(GuiManager guiManager, ItemManager itemManager) {
        this.guiManager = guiManager;
        this.itemManager = itemManager;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof AetherMenuHolder)) {
            return;
        }
        // Blockiere jede Art von Verschieben, Nehmen, Shift-Klick, Hotbar-Tausch oder Doppelklick
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getView().getTopInventory())) {
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        itemManager.getGuiAction(clicked).ifPresent(action -> guiManager.handleAction(player, action));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof AetherMenuHolder) {
            event.setCancelled(true);
        }
    }
}
