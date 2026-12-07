package de.aethersmp.core.ability;

import de.aethersmp.core.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;

import java.util.ArrayList;
import java.util.List;

/**
 * Prüft Safe-Zonen, Spawn-Schutz und PvP-Regeln, bevor Fähigkeiten wirken.
 */
public final class ProtectionChecker {

    private record SafeZoneBox(String worldName, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        boolean contains(Location loc) {
            if (loc.getWorld() == null || !loc.getWorld().getName().equalsIgnoreCase(worldName)) {
                return false;
            }
            return loc.getX() >= minX && loc.getX() <= maxX
                    && loc.getY() >= minY && loc.getY() <= maxY
                    && loc.getZ() >= minZ && loc.getZ() <= maxZ;
        }
    }

    private final ConfigManager configManager;
    private final List<SafeZoneBox> safeZones = new ArrayList<>();

    public ProtectionChecker(ConfigManager configManager) {
        this.configManager = configManager;
    }

    public void reload() {
        safeZones.clear();
        ConfigurationSection sec = configManager.getMainConfig().getConfigurationSection("protection.safe-zones");
        if (sec == null) {
            return;
        }
        for (String key : sec.getKeys(false)) {
            ConfigurationSection box = sec.getConfigurationSection(key);
            if (box == null) {
                continue;
            }
            String world = box.getString("world", "world");
            double x1 = box.getDouble("min-x");
            double y1 = box.getDouble("min-y");
            double z1 = box.getDouble("min-z");
            double x2 = box.getDouble("max-x");
            double y2 = box.getDouble("max-y");
            double z2 = box.getDouble("max-z");
            safeZones.add(new SafeZoneBox(
                    world,
                    Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
                    Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2)
            ));
        }
    }

    public boolean isInSafeZone(Location location) {
        if (location == null || location.getWorld() == null) {
            return true;
        }
        for (SafeZoneBox box : safeZones) {
            if (box.contains(location)) {
                return true;
            }
        }
        int spawnRadius = configManager.getMainConfig().getInt("protection.spawn-protection-radius", 16);
        if (spawnRadius > 0) {
            Location spawn = location.getWorld().getSpawnLocation();
            double dx = Math.abs(location.getX() - spawn.getX());
            double dz = Math.abs(location.getZ() - spawn.getZ());
            if (dx <= spawnRadius && dz <= spawnRadius) {
                return true;
            }
        }
        return false;
    }

    public boolean isWorldPvpAllowed(World world) {
        if (!configManager.getMainConfig().getBoolean("protection.respect-world-pvp", true)) {
            return true;
        }
        return world != null && !Boolean.FALSE.equals(world.getGameRuleValue(GameRules.PVP));
    }

    /**
     * Prüft, ob ein Zauberer eine Entität offensiv beeinflussen darf.
     */
    public boolean canAffectHostile(Player caster, Entity entity) {
        if (!(entity instanceof LivingEntity target)) {
            return false;
        }
        if (target.getUniqueId().equals(caster.getUniqueId())) {
            return false;
        }
        if (isInSafeZone(target.getLocation())) {
            return false;
        }
        if (target instanceof Tameable tameable && tameable.isTamed() && caster.getUniqueId().equals(tameable.getOwnerUniqueId())) {
            return false;
        }
        if (target instanceof Player targetPlayer) {
            if (!isWorldPvpAllowed(targetPlayer.getWorld())) {
                return false;
            }
            if (!Bukkit.getServer().isPrimaryThread()) {
                return false;
            }
            return true;
        }
        return true;
    }

    /**
     * Prüft, ob ein Spieler als Verbündeter (z. B. Heilung/Schutz) gilt.
     */
    public boolean isAlly(Player caster, LivingEntity entity) {
        return entity instanceof Player;
    }
}
