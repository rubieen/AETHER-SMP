package de.aethersmp.core.event;

import de.aethersmp.core.AetherSMP;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.energy.EnergyManager;
import de.aethersmp.core.item.AetherItemType;
import de.aethersmp.core.item.ItemManager;
import de.aethersmp.core.leveling.LevelingManager;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Breeze;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Ravager;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Modulares Basissystem für alle Aether-Events (Invasion, Crystal Rush, Ancient Temple, Boss, Tournament).
 */
public final class EventManager {

    private final AetherSMP plugin;
    private final ConfigManager configManager;
    private final EnergyManager energyManager;
    private final LevelingManager levelingManager;
    private final ItemManager itemManager;

    private final NamespacedKey eventEntityKey;

    private EventType activeEvent;
    private long eventEndMillis;
    private Location eventOrigin;
    private BossBar eventBossBar;
    private int tickTaskId = -1;
    private int autoStartTaskId = -1;

    private final List<UUID> spawnedEntities = new ArrayList<>();
    private final Map<UUID, Double> participationScore = new ConcurrentHashMap<>();

    public EventManager(
            AetherSMP plugin,
            ConfigManager configManager,
            EnergyManager energyManager,
            LevelingManager levelingManager,
            ItemManager itemManager
    ) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.energyManager = energyManager;
        this.levelingManager = levelingManager;
        this.itemManager = itemManager;
        this.eventEntityKey = new NamespacedKey(plugin, "event_entity");
    }

    public void startAutoScheduler() {
        stopAutoScheduler();
        if (!configManager.getMainConfig().getBoolean("events.auto-start-enabled", false)) {
            return;
        }
        long minutes = Math.max(10, configManager.getMainConfig().getLong("events.auto-start-interval-minutes", 90));
        long periodTicks = minutes * 60L * 20L;
        autoStartTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
            if (activeEvent != null || Bukkit.getOnlinePlayers().isEmpty()) {
                return;
            }
            EventType[] values = EventType.values();
            EventType chosen = values[(int) (System.currentTimeMillis() % values.length)];
            Player anchor = Bukkit.getOnlinePlayers().iterator().next();
            startEvent(chosen, anchor.getLocation(), Bukkit.getConsoleSender());
        }, periodTicks, periodTicks);
    }

    public void stopAutoScheduler() {
        if (autoStartTaskId != -1) {
            Bukkit.getScheduler().cancelTask(autoStartTaskId);
            autoStartTaskId = -1;
        }
    }

    public boolean isEventActive() {
        return activeEvent != null;
    }

    public EventType getActiveEvent() {
        return activeEvent;
    }

    public boolean startEvent(EventType type, Location origin, CommandSender initiator) {
        if (activeEvent != null) {
            configManager.send(initiator, "event.already-running", Map.of("event", activeEvent.getDisplayName()));
            return false;
        }
        if (origin == null || origin.getWorld() == null) {
            World defaultWorld = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().getFirst();
            if (defaultWorld == null) {
                return false;
            }
            origin = defaultWorld.getSpawnLocation();
        }

        this.activeEvent = type;
        this.eventOrigin = origin.clone();
        this.participationScore.clear();
        this.spawnedEntities.clear();

        int durationSec = configManager.getMainConfig().getInt("events.duration-seconds." + type.name(), 240);
        this.eventEndMillis = System.currentTimeMillis() + (durationSec * 1000L);

        Component title = configManager.parse("<gold><bold>" + type.getDisplayName() + "</bold> <gray>(" + durationSec + "s)");
        this.eventBossBar = BossBar.bossBar(title, 1.0f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showBossBar(eventBossBar);
            p.sendMessage(configManager.getMessage("event.started", Map.of(
                    "event", type.getDisplayName(),
                    "description", type.getDescription()
            )));
            p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 0.7f, 1.15f);
        }

        spawnEventContent(type, this.eventOrigin);

        tickTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> tickEvent(durationSec), 20L, 20L);
        return true;
    }

    private void spawnEventContent(EventType type, Location origin) {
        World world = origin.getWorld();
        if (world == null) {
            return;
        }
        switch (type) {
            case AETHER_INVASION -> {
                for (int i = 0; i < 6; i++) {
                    Location spawn = offsetAround(origin, 5.0);
                    LivingEntity mob = (LivingEntity) world.spawnEntity(spawn, i % 2 == 0 ? EntityType.WITHER_SKELETON : EntityType.BREEZE);
                    tagEventEntity(mob, "Aether-Invasor", 35.0);
                }
            }
            case CRYSTAL_RUSH -> {
                // Kristallwächter rund um den Zielkristall
                for (int i = 0; i < 4; i++) {
                    Location spawn = offsetAround(origin, 4.0);
                    Breeze guardian = (Breeze) world.spawnEntity(spawn, EntityType.BREEZE);
                    tagEventEntity(guardian, "Kristallwächter", 40.0);
                }
                world.spawnParticle(Particle.END_ROD, origin.clone().add(0, 1.5, 0), 50, 0.5, 1.0, 0.5, 0.05);
            }
            case ANCIENT_TEMPLE -> {
                for (int i = 0; i < 5; i++) {
                    Location spawn = offsetAround(origin, 6.0);
                    WitherSkeleton guard = (WitherSkeleton) world.spawnEntity(spawn, EntityType.WITHER_SKELETON);
                    tagEventEntity(guard, "Tempelwächter", 45.0);
                }
            }
            case AETHER_BOSS -> {
                Location spawn = offsetAround(origin, 3.0);
                Ravager boss = (Ravager) world.spawnEntity(spawn, EntityType.RAVAGER);
                tagEventEntity(boss, "Aether-Koloss [Boss]", 220.0);
            }
            case ARTIFACT_TOURNAMENT -> {
                // Turnier wertet PvP-Treffer/Siege im Zeitraum
                world.spawnParticle(Particle.TOTEM_OF_UNDYING, origin.clone().add(0, 1.2, 0), 40, 1.0, 0.8, 1.0, 0.1);
            }
        }
    }

    private void tagEventEntity(LivingEntity entity, String name, double maxHealth) {
        entity.customName(configManager.parse("<gradient:#63E6FF:#D9C589><bold>" + name + "</bold></gradient>"));
        entity.setCustomNameVisible(true);
        entity.setGlowing(true);
        var attr = entity.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null) {
            attr.setBaseValue(maxHealth);
            entity.setHealth(maxHealth);
        }
        entity.getPersistentDataContainer().set(eventEntityKey, PersistentDataType.STRING, activeEvent.name());
        spawnedEntities.add(entity.getUniqueId());
    }

    private Location offsetAround(Location origin, double radius) {
        double angle = Math.random() * Math.PI * 2;
        double dist = 1.5 + Math.random() * radius;
        Location loc = origin.clone().add(Math.cos(angle) * dist, 0, Math.sin(angle) * dist);
        loc.setY(origin.getWorld().getHighestBlockYAt(loc) + 1.0);
        return loc;
    }

    private void tickEvent(int totalDurationSec) {
        if (activeEvent == null) {
            return;
        }
        long now = System.currentTimeMillis();
        long remainSec = Math.max(0L, (eventEndMillis - now) / 1000L);

        if (eventBossBar != null) {
            float progress = Math.max(0.0f, Math.min(1.0f, (float) remainSec / Math.max(1, totalDurationSec)));
            eventBossBar.progress(progress);
            eventBossBar.name(configManager.parse(
                    "<gold><bold>" + activeEvent.getDisplayName() + "</bold> <gray>| Verbleibend: <aqua>" + remainSec + "s"
            ));
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.showBossBar(eventBossBar);
            }
        }

        if (activeEvent == EventType.CRYSTAL_RUSH && eventOrigin != null && eventOrigin.getWorld() != null) {
            eventOrigin.getWorld().spawnParticle(Particle.END_ROD, eventOrigin.clone().add(0, 1.3, 0), 8, 0.3, 0.6, 0.3, 0.02);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getWorld().equals(eventOrigin.getWorld()) && p.getLocation().distanceSquared(eventOrigin) <= 9.0) {
                    addParticipation(p.getUniqueId(), 2.0);
                }
            }
        }

        if (activeEvent != EventType.ARTIFACT_TOURNAMENT && !spawnedEntities.isEmpty()) {
            boolean anyAlive = false;
            for (UUID id : spawnedEntities) {
                Entity ent = Bukkit.getEntity(id);
                if (ent != null && !ent.isDead() && ent.isValid()) {
                    anyAlive = true;
                    break;
                }
            }
            if (!anyAlive) {
                endEvent(true);
                return;
            }
        }

        if (remainSec <= 0) {
            endEvent(true);
        }
    }

    public boolean isEventEntity(Entity entity) {
        if (entity == null) {
            return false;
        }
        return entity.getPersistentDataContainer().has(eventEntityKey, PersistentDataType.STRING);
    }

    public void addParticipation(UUID playerUuid, double points) {
        if (activeEvent == null || points <= 0) {
            return;
        }
        participationScore.merge(playerUuid, points, Double::sum);
    }

    public void endEvent(boolean distributeRewards) {
        if (activeEvent == null) {
            return;
        }
        EventType finished = activeEvent;
        if (tickTaskId != -1) {
            Bukkit.getScheduler().cancelTask(tickTaskId);
            tickTaskId = -1;
        }

        for (UUID id : spawnedEntities) {
            Entity ent = Bukkit.getEntity(id);
            if (ent != null && ent.isValid()) {
                ent.remove();
            }
        }
        spawnedEntities.clear();

        if (eventBossBar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.hideBossBar(eventBossBar);
            }
            eventBossBar = null;
        }

        if (distributeRewards) {
            List<Map.Entry<UUID, Double>> ranked = participationScore.entrySet().stream()
                    .sorted(Map.Entry.<UUID, Double>comparingByValue().reversed())
                    .toList();
            for (int i = 0; i < ranked.size(); i++) {
                Player p = Bukkit.getPlayer(ranked.get(i).getKey());
                if (p == null || !p.isOnline()) {
                    continue;
                }
                int shards = (i == 0) ? 4 : 2;
                levelingManager.addArtifactXp(p, i == 0 ? 180 : 90);
                energyManager.addEnergy(p, 35.0);
                giveReward(p, itemManager.createMaterialItem(AetherItemType.AETHER_SHARD, shards));
                if (i == 0 && (finished == EventType.AETHER_BOSS || finished == EventType.ANCIENT_TEMPLE)) {
                    giveReward(p, itemManager.createMaterialItem(AetherItemType.RELIC_FRAGMENT, 1));
                } else if (i == 0) {
                    giveReward(p, itemManager.createMaterialItem(AetherItemType.ANCIENT_RUNE, 1));
                }
            }
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(configManager.getMessage("event.ended", Map.of("event", finished.getDisplayName())));
        }

        activeEvent = null;
        eventOrigin = null;
        participationScore.clear();
    }

    private void giveReward(Player player, ItemStack stack) {
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(stack);
        for (ItemStack drop : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }
    }
}
