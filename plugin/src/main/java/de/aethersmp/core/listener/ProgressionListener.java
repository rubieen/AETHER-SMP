package de.aethersmp.core.listener;

import de.aethersmp.core.ability.AbilityManager;
import de.aethersmp.core.artifact.ArtifactType;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.energy.EnergyManager;
import de.aethersmp.core.event.EventManager;
import de.aethersmp.core.event.EventType;
import de.aethersmp.core.playerdata.PlayerDataManager;
import de.aethersmp.core.playerdata.PlayerProfile;
import de.aethersmp.core.quest.QuestManager;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;

/**
 * Verarbeitet Fortschritt (Energie für Gem-Level) aus Mobs, Erkundung, Abbau, Events
 * sowie die sofortige Boden-Zurücksetzung des Dash-Gem-Doppelsprungs.
 */
public final class ProgressionListener implements Listener {

    private final ConfigManager configManager;
    private final PlayerDataManager playerDataManager;
    private final EnergyManager energyManager;
    private final AbilityManager abilityManager;
    private final QuestManager questManager;
    private final EventManager eventManager;

    public ProgressionListener(
            ConfigManager configManager,
            PlayerDataManager playerDataManager,
            EnergyManager energyManager,
            AbilityManager abilityManager,
            QuestManager questManager,
            EventManager eventManager
    ) {
        this.configManager = configManager;
        this.playerDataManager = playerDataManager;
        this.energyManager = energyManager;
        this.abilityManager = abilityManager;
        this.questManager = questManager;
        this.eventManager = eventManager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        Entity dead = event.getEntity();
        Player killer = event.getEntity().getKiller();
        if (killer == null || dead instanceof Player) {
            return;
        }

        String mobName = dead.getType().name();
        String basePath = "energy.sources.mob-kill.special-mobs." + mobName;
        double energyGain = configManager.getMainConfig().contains(basePath + ".energy")
                ? configManager.getMainConfig().getDouble(basePath + ".energy")
                : configManager.getMainConfig().getDouble("energy.sources.mob-kill.default-energy", 12.0);

        energyManager.addEnergy(killer, energyGain);
        questManager.handleMobKill(killer, dead.getType(), QuestManager.isHostileEntity(dead));

        if (eventManager.isEventEntity(dead)) {
            eventManager.addParticipation(killer.getUniqueId(), 25.0);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) {
            return;
        }
        if (eventManager.isEventEntity(event.getEntity())) {
            eventManager.addParticipation(attacker.getUniqueId(), event.getFinalDamage());
        } else if (event.getEntity() instanceof Player && eventManager.isEventActive()
                && eventManager.getActiveEvent() == EventType.ARTIFACT_TOURNAMENT) {
            eventManager.addParticipation(attacker.getUniqueId(), event.getFinalDamage());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        if (energyManager.canRewardPvpEnergy(killer.getUniqueId(), victim.getUniqueId())) {
            double pvpEnergy = configManager.getMainConfig().getDouble("energy.sources.pvp.energy", 35.0);
            energyManager.addEnergy(killer, pvpEnergy);
        }
        if (eventManager.isEventActive() && eventManager.getActiveEvent() == EventType.ARTIFACT_TOURNAMENT) {
            eventManager.addParticipation(killer.getUniqueId(), 40.0);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null) {
            return;
        }
        Player player = event.getPlayer();
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (!profile.hasArtifact()) {
            return;
        }

        if (profile.getArtifact() == ArtifactType.DASH) {
            abilityManager.syncDashDoubleJumpState(player);
        }

        if (event.getFrom().getChunk().getX() == event.getTo().getChunk().getX()
                && event.getFrom().getChunk().getZ() == event.getTo().getChunk().getZ()) {
            return;
        }
        String biomeKey = event.getTo().getBlock().getBiome().getKey().toString();
        if (profile.markBiomeDiscovered(biomeKey)) {
            double e = configManager.getMainConfig().getDouble("energy.sources.exploration.biome-discovery-energy", 45.0);
            energyManager.addEnergy(player, e);
            questManager.handleBiomeDiscovery(player, biomeKey);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        questManager.handleMaterialCollect(player, event.getItem().getItemStack().getType(), event.getItem().getItemStack().getAmount());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (event.isDropItems()) {
            questManager.handleMaterialCollect(event.getPlayer(), event.getBlock().getType(), 1);
        }
    }
}
