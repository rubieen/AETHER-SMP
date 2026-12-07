package de.aethersmp.core.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/**
 * Eigener InventoryHolder zur sicheren Identifizierung aller AetherSMP-GUIs.
 */
public final class AetherMenuHolder implements InventoryHolder {

    private final AetherMenuType menuType;
    private Inventory inventory;

    public AetherMenuHolder(AetherMenuType menuType) {
        this.menuType = menuType;
    }

    public AetherMenuType getMenuType() {
        return menuType;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
