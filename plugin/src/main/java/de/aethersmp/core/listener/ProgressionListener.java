package de.aethersmp.core.listener;

import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.energy.EnergyManager;
import de.aethersmp.core.event.EventManager;
import de.aethersmp.core.event.EventType;
import de.aethersmp.core.leveling.LevelingManager;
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
 * Verarbeitet Fortschritt aus Mobs, Erkundung, Abbau, Events und kontrolliertem PvP.
 */
public final class ProgressionListener implements Listener {

    private final ConfigManager configManager;
    private final PlayerDataManager playerDataManager;
    private final EnergyManager energyManager;
    private final LevelingManager levelingManager;
    private final QuestManager questManager;
    private final EventManager eventManager;

    public ProgressionListener(
            ConfigManager configManager,
            PlayerDataManager playerDataManager,
            EnergyManager energyManager,
            LevelingManager levelingManager,
            QuestManager questManager,
            EventManager eventManager
    ) {
        this.configManager = configManager;
        this.playerDataManager = playerDataManager;
        this.energyManager = energyManager;
        this.levelingManager = levelingManager;
        this.questManager = questManager;
        this.eventManager = eventManager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        Entity dead = event.getEntity();
        Player killer = event.getEntity().getKiller();
        if (killer == null) {
            return;
        }
        if (dead instanceof Player) {
            return;
        }

        String mobName = dead.getType().name();
        String basePath = "energy.sources.mob-kill.special-mobs." + mobName;
        double energyGain = configManager.getMainConfig().contains(basePath + ".energy")
                ? configManager.getMainConfig().getDouble(basePath + ".energy")
                : configManager.getMainConfig().getDouble("energy.sources.mob-kill.default-energy", 3.0);
        int xpGain = configManager.getMainConfig().contains(basePath + ".xp")
                ? configManager.getMainConfig().getInt(basePath + ".xp")
                : configManager.getMainConfig().getInt("energy.sources.mob-kill.default-xp", 12);

        energyManager.addEnergy(killer, energyGain);
        levelingManager.addArtifactXp(killer, xpGain);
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
            double pvpEnergy = configManager.getMainConfig().getDouble("energy.sources.pvp.energy", 15.0);
            int pvpXp = configManager.getMainConfig().getInt("energy.sources.pvp.xp", 35);
            energyManager.addEnergy(killer, pvpEnergy);
            levelingManager.addArtifactXp(killer, pvpXp);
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
        if (event.getFrom().getChunk().getX() == event.getTo().getChunk().getX()
                && event.getFrom().getChunk().getZ() == event.getTo().getChunk().getZ()) {
            return;
        }
        Player player = event.getPlayer();
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (!profile.hasArtifact()) {
            return;
        }
        String biomeKey = event.getTo().getBlock().getBiome().getKey().toString();
        if (profile.markBiomeDiscovered(biomeKey)) {
            double e = configManager.getMainConfig().getDouble("energy.sources.exploration.biome-discovery-energy", 12.0);
            int xp = configManager.getMainConfig().getInt("energy.sources.exploration.biome-discovery-xp", 45);
            energyManager.addEnergy(player, e);
            levelingManager.addArtifactXp(player, xp);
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
