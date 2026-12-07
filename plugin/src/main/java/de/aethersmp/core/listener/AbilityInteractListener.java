package de.aethersmp.core.listener;

import de.aethersmp.core.ability.AbilityManager;
import de.aethersmp.core.ability.AbilitySlot;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.energy.EnergyManager;
import de.aethersmp.core.item.AetherItemType;
import de.aethersmp.core.item.ItemManager;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.Optional;

/**
 * Verarbeitet Rechtsklicks auf Gems/Energiekerne, Doppelsprung (Dash-Gem)
 * sowie passive Schadensreduktionen.
 */
public final class AbilityInteractListener implements Listener {

    private final ConfigManager configManager;
    private final ItemManager itemManager;
    private final AbilityManager abilityManager;
    private final EnergyManager energyManager;

    public AbilityInteractListener(
            ConfigManager configManager,
            ItemManager itemManager,
            AbilityManager abilityManager,
            EnergyManager energyManager
    ) {
        this.configManager = configManager;
        this.itemManager = itemManager;
        this.abilityManager = abilityManager;
        this.energyManager = energyManager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (abilityManager.tryDoubleJump(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        EquipmentSlot hand = event.getHand();
        if (hand != EquipmentSlot.HAND && hand != EquipmentSlot.OFF_HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = event.getPlayer();
        ItemStack handItem = hand == EquipmentSlot.HAND
                ? player.getInventory().getItemInMainHand()
                : player.getInventory().getItemInOffHand();
        Optional<AetherItemType> typeOpt = itemManager.identifyItem(handItem);
        if (typeOpt.isEmpty()) {
            return;
        }

        // Wenn in der Offhand und auf interaktive Blöcke (Truhe, Tür, Schalter) geklickt wird, normale Block-Interaktion zulassen
        if (hand == EquipmentSlot.OFF_HAND
                && action == Action.RIGHT_CLICK_BLOCK
                && event.getClickedBlock() != null
                && !player.isSneaking()) {
            var block = event.getClickedBlock();
            if (block.getBlockData() instanceof org.bukkit.block.data.Openable
                    || block.getBlockData() instanceof org.bukkit.block.data.type.Switch
                    || block.getState() instanceof org.bukkit.inventory.InventoryHolder) {
                return;
            }
        }

        AetherItemType type = typeOpt.get();
        if (type == AetherItemType.ENERGY_CORE) {
            event.setCancelled(true);
            handleEnergyCoreUse(player, hand, handItem);
            return;
        }

        if (type.isArtifactItem()) {
            event.setCancelled(true);
            if (!itemManager.isOwnArtifact(player, handItem)) {
                configManager.send(player, "item.forged-removed");
                if (hand == EquipmentSlot.HAND) {
                    player.getInventory().setItemInMainHand(null);
                } else {
                    player.getInventory().setItemInOffHand(null);
                }
                return;
            }
            if (player.isSneaking() && configManager.getMainConfig().getBoolean("abilities.trigger.shift-right-click-ultimate", true)) {
                abilityManager.castAbility(player, AbilitySlot.ULTIMATE);
            } else if (configManager.getMainConfig().getBoolean("abilities.trigger.right-click-artifact", true)) {
                abilityManager.castAbility(player, AbilitySlot.ACTIVE_1);
            }
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        if (!configManager.getMainConfig().getBoolean("abilities.trigger.swap-hand-casts-active", false)) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack main = player.getInventory().getItemInMainHand();
        if (itemManager.isOwnArtifact(player, main)) {
            event.setCancelled(true);
            abilityManager.castAbility(player, player.isSneaking() ? AbilitySlot.ULTIMATE : AbilitySlot.ACTIVE_1);
        }
    }

    private void handleEnergyCoreUse(Player player, EquipmentSlot hand, ItemStack handItem) {
        double max = energyManager.getMaxEnergy();
        if (energyManager.getEnergy(player) >= max) {
            configManager.send(player, "energy.full-cannot-use-core");
            return;
        }
        double restore = configManager.getMainConfig().getDouble("energy.core-item.restore-amount", 50.0);
        double gained = energyManager.addEnergy(player, restore);
        if (gained <= 0) {
            configManager.send(player, "energy.full-cannot-use-core");
            return;
        }
        if (handItem.getAmount() <= 1) {
            if (hand == EquipmentSlot.HAND) {
                player.getInventory().setItemInMainHand(null);
            } else {
                player.getInventory().setItemInOffHand(null);
            }
        } else {
            handItem.setAmount(handItem.getAmount() - 1);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_HIT, 1.0f, 1.4f);
        player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation().add(0, 1.1, 0), 20, 0.4, 0.5, 0.4, 0.04);
        configManager.send(player, "energy.core-used", Map.of(
                "amount", String.format("%.0f", gained),
                "current", String.format("%.0f", energyManager.getEnergy(player)),
                "max", String.format("%.0f", max)
        ));
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.FIRE
                || cause == EntityDamageEvent.DamageCause.FIRE_TICK
                || cause == EntityDamageEvent.DamageCause.LAVA) {
            double mult = abilityManager.getFireDamageMultiplier(player);
            if (mult < 1.0) {
                event.setDamage(event.getDamage() * mult);
            }
        } else if (cause == EntityDamageEvent.DamageCause.FALL) {
            double mult = abilityManager.getFallDamageMultiplier(player);
            if (mult <= 0.0) {
                event.setCancelled(true);
            } else if (mult < 1.0) {
                event.setDamage(event.getDamage() * mult);
            }
        }
    }
}
