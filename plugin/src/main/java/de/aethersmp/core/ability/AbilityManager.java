package de.aethersmp.core.ability;

import de.aethersmp.core.AetherSMP;
import de.aethersmp.core.artifact.ArtifactType;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.energy.EnergyManager;
import de.aethersmp.core.item.ItemManager;
import de.aethersmp.core.leveling.ArtifactLevel;
import de.aethersmp.core.playerdata.PlayerDataManager;
import de.aethersmp.core.playerdata.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Steuert alle passiven und aktiven Gem-Fähigkeiten.
 * Fähigkeiten verbrauchen keine Energie, sondern besitzen ausschließlich Abklingzeiten.
 */
public final class AbilityManager {

    private final AetherSMP plugin;
    private final ConfigManager configManager;
    private final PlayerDataManager playerDataManager;
    private final EnergyManager energyManager;
    private final ItemManager itemManager;
    private final ProtectionChecker protectionChecker;

    private final Set<UUID> activeCastLock = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> lastCastTickMs = new ConcurrentHashMap<>();
    private final Set<UUID> doubleJumpReady = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> safeFallUntil = new ConcurrentHashMap<>();

    private long tickCounter = 0L;
    private int passiveTaskId = -1;

    public AbilityManager(
            AetherSMP plugin,
            ConfigManager configManager,
            PlayerDataManager playerDataManager,
            EnergyManager energyManager,
            ItemManager itemManager,
            ProtectionChecker protectionChecker
    ) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.playerDataManager = playerDataManager;
        this.energyManager = energyManager;
        this.itemManager = itemManager;
        this.protectionChecker = protectionChecker;
    }

    public void startTasks() {
        stopTasks();
        int intervalTicks = Math.max(10, configManager.getMainConfig().getInt("abilities.tick-interval-ticks", 20));
        passiveTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
            tickCounter += intervalTicks;
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (!player.isOnline() || player.isDead()) {
                    continue;
                }
                PlayerProfile profile = playerDataManager.getProfile(player);
                if (!profile.hasArtifact()) {
                    continue;
                }
                applyPassiveTick(player, profile);
                boolean holdingArtifact = itemManager.isOwnArtifact(player, player.getInventory().getItemInMainHand())
                        || itemManager.isOwnArtifact(player, player.getInventory().getItemInOffHand());
                if (energyManager.shouldShowActionBar(player, holdingArtifact)) {
                    energyManager.sendEnergyActionBar(player);
                }
            }
        }, intervalTicks, intervalTicks);
    }

    public void stopTasks() {
        if (passiveTaskId != -1) {
            Bukkit.getScheduler().cancelTask(passiveTaskId);
            passiveTaskId = -1;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            cleanupPlayer(player);
        }
        activeCastLock.clear();
        lastCastTickMs.clear();
        doubleJumpReady.clear();
        safeFallUntil.clear();
    }

    public void cleanupPlayer(Player player) {
        UUID uuid = player.getUniqueId();
        doubleJumpReady.remove(uuid);
        safeFallUntil.remove(uuid);
        if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
    }

    /**
     * Aktiviert bzw. lädt den Doppelsprung für Dash-Gem-Besitzer nach Bodenkontakt.
     */
    public void syncDashDoubleJumpState(Player player) {
        if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) {
            return;
        }
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (profile.getArtifact() != ArtifactType.DASH) {
            if (doubleJumpReady.remove(player.getUniqueId())) {
                player.setFlying(false);
                player.setAllowFlight(false);
            }
            return;
        }
        if (player.isGliding()) {
            player.setAllowFlight(false);
            return;
        }
        if (isStandingOnGround(player)) {
            doubleJumpReady.add(player.getUniqueId());
            if (!player.getAllowFlight()) {
                player.setAllowFlight(true);
            }
        }
    }

    /**
     * Löst den Doppelsprung des Dash-Gems aus (über PlayerToggleFlightEvent).
     * Gibt true zurück, wenn das Flight-Event als Doppelsprung abgefangen wurde.
     */
    public boolean tryDoubleJump(Player player) {
        if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) {
            return false;
        }
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (profile.getArtifact() != ArtifactType.DASH) {
            return false;
        }
        if (player.isGliding() || !doubleJumpReady.remove(player.getUniqueId())) {
            player.setFlying(false);
            player.setAllowFlight(false);
            return true;
        }

        player.setFlying(false);
        player.setAllowFlight(false);

        ConfigurationSection sec = getAbilitySection(ArtifactType.DASH, AbilitySlot.PASSIVE);
        double upward = profile.getLevel() >= 3
                ? (sec != null ? sec.getDouble("level3-upward-velocity", 0.66) : 0.66)
                : (sec != null ? sec.getDouble("upward-velocity", 0.58) : 0.58);
        double forward = sec != null ? sec.getDouble("forward-boost", 0.36) : 0.36;
        int safeFallSec = sec != null ? sec.getInt("safe-fall-seconds", 3) : 3;

        Vector horiz = player.getLocation().getDirection().setY(0);
        if (horiz.lengthSquared() > 1e-4) {
            horiz.normalize().multiply(forward);
        }
        Vector velocity = horiz.setY(upward);
        player.setVelocity(velocity);
        player.setFallDistance(0f);
        markSafeFall(player, safeFallSec);

        World world = player.getWorld();
        world.spawnParticle(Particle.CLOUD, player.getLocation().add(0, 0.2, 0), 14, 0.35, 0.1, 0.35, 0.05);
        world.spawnParticle(Particle.END_ROD, player.getLocation().add(0, 0.2, 0), 6, 0.25, 0.1, 0.25, 0.03);
        world.playSound(player.getLocation(), Sound.ENTITY_BREEZE_JUMP, 0.9f, 1.35f);
        return true;
    }

    public boolean hasSafeFall(Player player) {
        Long until = safeFallUntil.get(player.getUniqueId());
        return until != null && System.currentTimeMillis() <= until;
    }

    private void markSafeFall(Player player, int seconds) {
        if (seconds > 0) {
            safeFallUntil.put(player.getUniqueId(), System.currentTimeMillis() + (seconds * 1000L));
        }
    }

    private boolean isStandingOnGround(Player player) {
        Location below = player.getLocation().subtract(0, 0.15, 0);
        return below.getBlock().getType().isSolid() || player.isInWater();
    }

    private void applyPassiveTick(Player player, PlayerProfile profile) {
        ArtifactType type = profile.getArtifact();
        int level = profile.getLevel();
        ConfigurationSection sec = getAbilitySection(type, AbilitySlot.PASSIVE);
        if (sec == null) {
            return;
        }

        switch (type) {
            case DASH -> syncDashDoubleJumpState(player);
            case INFERNO -> {
                int fireResSec = sec.getInt("fire-resistance-seconds", 0);
                if (fireResSec > 0) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, fireResSec * 20, 0, true, false, false));
                }
            }
            case TIDAL -> {
                if (player.isInWater() || player.isInRain()) {
                    int amp = level >= 3
                            ? sec.getInt("level3-dolphins-grace-amplifier", 1)
                            : sec.getInt("dolphins-grace-amplifier", 0);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 50, amp, true, false, false));
                    int breathSec = sec.getInt("water-breathing-seconds", 4);
                    if (breathSec > 0 && player.isUnderWater()) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, breathSec * 20, 0, true, false, false));
                    }
                }
            }
            case VERDANT -> {
                int interval = Math.max(20, sec.getInt("interval-ticks", 80));
                if (tickCounter % interval == 0) {
                    int minFood = sec.getInt("min-food-level", 14);
                    Block under = player.getLocation().subtract(0, 0.5, 0).getBlock();
                    boolean onNature = isNatureBlock(under.getType());
                    if ((player.getFoodLevel() >= minFood || onNature) && player.getHealth() < getMaxHealth(player)) {
                        double heal = level >= 3
                                ? sec.getDouble("level3-heal-amount", 1.5)
                                : sec.getDouble("heal-amount", 1.0);
                        player.setHealth(Math.min(getMaxHealth(player), player.getHealth() + heal));
                    }
                }
            }
            case VOLT -> {
                int preventAbove = sec.getInt("prevent-stacking-above-amplifier", 1);
                PotionEffect existing = player.getPotionEffect(PotionEffectType.SPEED);
                if (existing == null || existing.getAmplifier() < preventAbove) {
                    int amp = level >= 3
                            ? sec.getInt("level3-speed-amplifier", 0)
                            : sec.getInt("speed-amplifier", 0);
                    if (existing == null || existing.getDuration() < 40) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 55, amp, true, false, false));
                    }
                }
            }
            case SOLIS -> {
                int triggerLight = sec.getInt("min-light-level-trigger", 7);
                if (player.getLocation().getBlock().getLightLevel() <= triggerLight) {
                    int secDur = sec.getInt("night-vision-seconds", 14);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, secDur * 20, 0, true, false, false));
                }
            }
            case UMBRA -> {
                // Fallschaden-Reduktion erfolgt ereignisbasiert in getFallDamageMultiplier()
            }
        }
    }

    public double getFireDamageMultiplier(Player player) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (!profile.hasArtifact() || profile.getArtifact() != ArtifactType.INFERNO) {
            return 1.0;
        }
        ConfigurationSection sec = getAbilitySection(ArtifactType.INFERNO, AbilitySlot.PASSIVE);
        if (sec == null) {
            return 1.0;
        }
        double reduction = profile.getLevel() >= 3
                ? sec.getDouble("level3-fire-damage-reduction", 0.65)
                : sec.getDouble("fire-damage-reduction", 0.45);
        return Math.max(0.15, Math.min(1.0, 1.0 - reduction));
    }

    public double getFallDamageMultiplier(Player player) {
        if (hasSafeFall(player)) {
            return 0.0;
        }
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (!profile.hasArtifact()) {
            return 1.0;
        }
        ArtifactType type = profile.getArtifact();
        if (type != ArtifactType.UMBRA && type != ArtifactType.DASH) {
            return 1.0;
        }
        ConfigurationSection sec = getAbilitySection(type, AbilitySlot.PASSIVE);
        if (sec == null) {
            return 1.0;
        }
        double reduction = profile.getLevel() >= 3
                ? sec.getDouble("level3-fall-damage-reduction", 0.50)
                : sec.getDouble("fall-damage-reduction", 0.35);
        return Math.max(0.15, Math.min(1.0, 1.0 - reduction));
    }

    public double getEffectiveCooldownSeconds(PlayerProfile profile, ConfigurationSection sec, AbilitySlot slot) {
        double base = sec.getDouble("cooldown-seconds", slot == AbilitySlot.ULTIMATE ? 40.0 : 10.0);
        double lvl3Mult = profile.getLevel() >= 3
                ? configManager.getAbilitiesConfig().getDouble("scaling.level3-cooldown-multiplier", 0.90)
                : 1.0;
        double lvl4Mult = profile.getLevel() >= 4
                ? configManager.getAbilitiesConfig().getDouble("scaling.level4-cooldown-multiplier", 0.85)
                : 1.0;
        return Math.round(base * lvl3Mult * lvl4Mult * 10.0) / 10.0;
    }

    public boolean castAbility(Player player, AbilitySlot slot) {
        if (slot == AbilitySlot.PASSIVE) {
            return false;
        }
        long now = System.currentTimeMillis();
        Long last = lastCastTickMs.get(player.getUniqueId());
        if (last != null && (now - last) < 250L) {
            return false;
        }
        if (!activeCastLock.add(player.getUniqueId())) {
            return false;
        }

        try {
            PlayerProfile profile = playerDataManager.getProfile(player);
            if (!profile.hasArtifact()) {
                configManager.send(player, "artifact.none-selected");
                return false;
            }
            if (profile.getLevel() < slot.getUnlockLevel()) {
                ArtifactLevel reqLevel = ArtifactLevel.fromInt(slot.getUnlockLevel());
                configManager.send(player, "ability.locked", Map.of(
                        "level", String.valueOf(slot.getUnlockLevel()),
                        "title", reqLevel.getDefaultTitle()
                ));
                return false;
            }

            ArtifactType type = profile.getArtifact();
            ConfigurationSection sec = getAbilitySection(type, slot);
            if (sec == null) {
                return false;
            }

            String abilityName = sec.getString("name", slot.getLabel());
            String cdKey = type.name() + "_" + slot.name();
            long cdUntil = profile.getCooldownUntil(cdKey);
            if (cdUntil > now) {
                long remainSec = Math.max(1L, (cdUntil - now + 999L) / 1000L);
                configManager.send(player, "ability.cooldown", Map.of(
                        "ability", abilityName,
                        "seconds", String.valueOf(remainSec)
                ));
                return false;
            }

            if (protectionChecker.isInSafeZone(player.getLocation()) && isOffensiveOrAreaRestricted(type, slot)) {
                configManager.send(player, "ability.blocked-safezone");
                return false;
            }

            double powerMult = profile.getLevel() >= 4
                    ? configManager.getAbilitiesConfig().getDouble("scaling.level4-power-multiplier", 1.20)
                    : 1.0;

            boolean executed = executeAbility(player, type, slot, sec, powerMult);
            if (!executed) {
                return false;
            }

            double cooldownSec = getEffectiveCooldownSeconds(profile, sec, slot);
            profile.setCooldownUntil(cdKey, now + Math.round(cooldownSec * 1000.0));
            lastCastTickMs.put(player.getUniqueId(), now);

            configManager.send(player, "ability.cast-success", Map.of(
                    "ability", abilityName,
                    "cooldown", String.format("%.1f", cooldownSec)
            ));
            return true;
        } finally {
            activeCastLock.remove(player.getUniqueId());
        }
    }

    private boolean isOffensiveOrAreaRestricted(ArtifactType type, AbilitySlot slot) {
        if (type == ArtifactType.VERDANT && slot == AbilitySlot.ULTIMATE) {
            return false;
        }
        return !(type == ArtifactType.DASH && slot == AbilitySlot.ACTIVE_1);
    }

    private boolean executeAbility(Player player, ArtifactType type, AbilitySlot slot, ConfigurationSection sec, double powerMult) {
        return switch (type) {
            case DASH -> slot == AbilitySlot.ACTIVE_1
                    ? castDashWind(player, sec, powerMult)
                    : castDashHurricane(player, sec, powerMult);
            case INFERNO -> slot == AbilitySlot.ACTIVE_1
                    ? castInfernoWave(player, sec, powerMult)
                    : castInfernoBurst(player, sec, powerMult);
            case TIDAL -> slot == AbilitySlot.ACTIVE_1
                    ? castTidalPulse(player, sec, powerMult)
                    : castTidalTsunami(player, sec, powerMult);
            case VERDANT -> slot == AbilitySlot.ACTIVE_1
                    ? castVerdantRoots(player, sec, powerMult)
                    : castVerdantBlessing(player, sec, powerMult);
            case VOLT -> slot == AbilitySlot.ACTIVE_1
                    ? castVoltArc(player, sec, powerMult)
                    : castVoltStorm(player, sec, powerMult);
            case UMBRA -> slot == AbilitySlot.ACTIVE_1
                    ? castUmbraCloak(player, sec, powerMult)
                    : castUmbraRift(player, sec);
            case SOLIS -> slot == AbilitySlot.ACTIVE_1
                    ? castSolisPulse(player, sec, powerMult)
                    : castSolisAura(player, sec, powerMult);
        };
    }

    private boolean castDashWind(Player player, ConfigurationSection sec, double powerMult) {
        double dashPower = sec.getDouble("dash-power", 1.55) * Math.min(1.2, powerMult);
        double vertical = sec.getDouble("vertical-boost", 0.25);
        int safeFallSec = sec.getInt("safe-fall-seconds", 3);
        int particles = sec.getInt("particles", 26);

        Vector dir = player.getLocation().getDirection().normalize();
        Vector vel = dir.multiply(dashPower);
        vel.setY(Math.max(0.18, Math.min(0.65, vel.getY() + vertical)));
        player.setVelocity(vel);
        player.setFallDistance(0f);
        markSafeFall(player, safeFallSec);

        World world = player.getWorld();
        world.spawnParticle(Particle.CLOUD, player.getLocation().add(0, 0.8, 0), particles / 2, 0.35, 0.35, 0.35, 0.08);
        world.spawnParticle(Particle.END_ROD, player.getLocation().add(0, 0.8, 0), particles / 2, 0.3, 0.3, 0.3, 0.06);
        world.playSound(player.getLocation(), Sound.ENTITY_BREEZE_SLIDE, 1.0f, 1.25f);
        return true;
    }

    private boolean castDashHurricane(Player player, ConfigurationSection sec, double powerMult) {
        double range = sec.getDouble("range", 6.0);
        double knockback = sec.getDouble("knockback", 1.45);
        double damage = sec.getDouble("damage", 6.5) * powerMult;
        double dashPower = sec.getDouble("dash-power", 1.75) * Math.min(1.2, powerMult);
        double vertical = sec.getDouble("vertical-boost", 0.65);
        int safeFallSec = sec.getInt("safe-fall-seconds", 5);
        int particles = sec.getInt("particles", 70);

        Location center = player.getLocation().add(0, 0.6, 0);
        World world = player.getWorld();
        spawnRingParticles(world, center, Particle.CLOUD, range * 0.8, particles / 2);
        spawnRingParticles(world, center, Particle.END_ROD, range, particles / 2);
        world.playSound(center, Sound.ENTITY_BREEZE_WIND_BURST, 1.1f, 0.95f);

        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (!protectionChecker.canAffectHostile(player, entity)) {
                continue;
            }
            LivingEntity target = (LivingEntity) entity;
            target.damage(damage, player);
            Vector push = target.getLocation().toVector().subtract(center.toVector()).normalize().multiply(knockback).setY(0.5);
            target.setVelocity(push);
        }

        Vector dir = player.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() > 1e-4) {
            dir.normalize().multiply(dashPower);
        }
        player.setVelocity(dir.setY(vertical));
        player.setFallDistance(0f);
        markSafeFall(player, safeFallSec);

        // Lädt Doppelsprung sofort wieder auf
        if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE) {
            doubleJumpReady.add(player.getUniqueId());
            player.setAllowFlight(true);
        }
        return true;
    }

    private boolean castInfernoWave(Player player, ConfigurationSection sec, double powerMult) {
        double range = sec.getDouble("range", 7.5);
        double knockback = sec.getDouble("knockback", 0.95) * Math.min(1.25, powerMult);
        double damage = sec.getDouble("damage", 4.0) * powerMult;
        int fireTicks = sec.getInt("fire-ticks", 60);
        int particles = sec.getInt("particles", 28);

        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        World world = player.getWorld();
        for (int i = 1; i <= 7; i++) {
            Location point = eye.clone().add(dir.clone().multiply(i * (range / 7.0)));
            world.spawnParticle(Particle.FLAME, point, Math.max(2, particles / 7), 0.35, 0.25, 0.35, 0.02);
        }
        world.playSound(player.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1.0f, 0.95f);

        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (!protectionChecker.canAffectHostile(player, entity)) {
                continue;
            }
            Vector toEntity = entity.getLocation().toVector().subtract(player.getLocation().toVector());
            if (toEntity.lengthSquared() < 0.01 || toEntity.normalize().dot(dir) > 0.35) {
                LivingEntity target = (LivingEntity) entity;
                target.damage(damage, player);
                target.setFireTicks(Math.max(target.getFireTicks(), fireTicks));
                Vector push = dir.clone().multiply(knockback).setY(0.32);
                target.setVelocity(target.getVelocity().add(push));
            }
        }
        return true;
    }

    private boolean castInfernoBurst(Player player, ConfigurationSection sec, double powerMult) {
        double range = sec.getDouble("range", 6.5);
        double knockback = sec.getDouble("knockback", 1.35);
        double damage = sec.getDouble("damage", 8.5) * powerMult;
        int fireTicks = sec.getInt("fire-ticks", 100);
        int particles = sec.getInt("particles", 70);

        Location center = player.getLocation().add(0, 0.8, 0);
        World world = player.getWorld();
        spawnRingParticles(world, center, Particle.FLAME, range, particles);
        world.spawnParticle(Particle.LAVA, center, 20, 1.2, 0.5, 1.2, 0.1);
        world.playSound(center, Sound.ENTITY_BLAZE_SHOOT, 1.2f, 0.65f);

        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (!protectionChecker.canAffectHostile(player, entity)) {
                continue;
            }
            LivingEntity target = (LivingEntity) entity;
            target.damage(damage, player);
            target.setFireTicks(Math.max(target.getFireTicks(), fireTicks));
            Vector push = target.getLocation().toVector().subtract(center.toVector()).normalize().multiply(knockback).setY(0.45);
            target.setVelocity(push);
        }
        return true;
    }

    private boolean castTidalPulse(Player player, ConfigurationSection sec, double powerMult) {
        double range = sec.getDouble("range", 9.0);
        double knockback = sec.getDouble("knockback", 1.25) * Math.min(1.25, powerMult);
        double damage = sec.getDouble("damage", 3.5) * powerMult;
        int slowSec = sec.getInt("slow-seconds", 2);
        int particles = sec.getInt("particles", 30);

        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        World world = player.getWorld();
        for (int i = 1; i <= 8; i++) {
            Location point = eye.clone().add(dir.clone().multiply(i * (range / 8.0)));
            world.spawnParticle(Particle.SPLASH, point, Math.max(3, particles / 8), 0.3, 0.3, 0.3, 0.05);
            world.spawnParticle(Particle.BUBBLE_POP, point, 2, 0.2, 0.2, 0.2, 0.02);
        }
        world.playSound(player.getLocation(), Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.0f, 1.1f);

        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (!protectionChecker.canAffectHostile(player, entity)) {
                continue;
            }
            Vector toEntity = entity.getLocation().toVector().subtract(player.getLocation().toVector());
            if (toEntity.lengthSquared() < 0.01 || toEntity.normalize().dot(dir) > 0.45) {
                LivingEntity target = (LivingEntity) entity;
                target.damage(damage, player);
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slowSec * 20, 1));
                target.setVelocity(dir.clone().multiply(knockback).setY(0.35));
            }
        }
        return true;
    }

    private boolean castTidalTsunami(Player player, ConfigurationSection sec, double powerMult) {
        double range = sec.getDouble("range", 7.5);
        double knockback = sec.getDouble("knockback", 1.6);
        double damage = sec.getDouble("damage", 7.5) * powerMult;
        int slowSec = sec.getInt("slow-seconds", 4);
        int particles = sec.getInt("particles", 80);

        Location center = player.getLocation().add(0, 0.8, 0);
        World world = player.getWorld();
        spawnRingParticles(world, center, Particle.SPLASH, range, particles);
        spawnRingParticles(world, center.clone().add(0, 0.7, 0), Particle.DRIPPING_WATER, range * 0.75, particles / 2);
        world.playSound(center, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.8f, 1.35f);

        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (!protectionChecker.canAffectHostile(player, entity)) {
                continue;
            }
            LivingEntity target = (LivingEntity) entity;
            target.damage(damage, player);
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slowSec * 20, 2));
            Vector push = target.getLocation().toVector().subtract(center.toVector()).normalize().multiply(knockback).setY(0.5);
            target.setVelocity(push);
        }
        return true;
    }

    private boolean castVerdantRoots(Player player, ConfigurationSection sec, double powerMult) {
        double range = sec.getDouble("range", 6.5);
        int durationSec = (int) Math.round(sec.getInt("duration-seconds", 4) * Math.min(1.25, powerMult));
        int amp = sec.getInt("slowness-amplifier", 2);
        double damage = sec.getDouble("damage", 2.5) * powerMult;
        int particles = sec.getInt("particles", 32);

        Location center = player.getLocation();
        World world = player.getWorld();
        spawnRingParticles(world, center.clone().add(0, 0.3, 0), Particle.HAPPY_VILLAGER, range * 0.85, particles);
        world.playSound(center, Sound.BLOCK_AZALEA_LEAVES_BREAK, 1.2f, 0.85f);

        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (!protectionChecker.canAffectHostile(player, entity)) {
                continue;
            }
            LivingEntity target = (LivingEntity) entity;
            target.damage(damage, player);
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, durationSec * 20, amp));
            target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, durationSec * 20, 0));
        }
        return true;
    }

    private boolean castVerdantBlessing(Player player, ConfigurationSection sec, double powerMult) {
        double range = sec.getDouble("range", 7.0);
        int durationSec = sec.getInt("duration-seconds", 8);
        int regenAmp = sec.getInt("regeneration-amplifier", 1);
        int resAmp = sec.getInt("resistance-amplifier", 0);
        double instantHeal = sec.getDouble("instant-heal", 4.0) * powerMult;
        int particles = sec.getInt("particles", 65);

        Location center = player.getLocation().add(0, 0.6, 0);
        World world = player.getWorld();
        spawnRingParticles(world, center, Particle.HAPPY_VILLAGER, range, particles);
        world.playSound(center, Sound.BLOCK_BEACON_ACTIVATE, 0.9f, 1.4f);

        healAndBlessAlly(player, instantHeal, durationSec, regenAmp, resAmp);
        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (entity instanceof Player ally && !ally.getUniqueId().equals(player.getUniqueId())
                    && protectionChecker.isAlly(player, ally)) {
                healAndBlessAlly(ally, instantHeal, durationSec, regenAmp, resAmp);
            }
        }
        return true;
    }

    private void healAndBlessAlly(Player target, double instantHeal, int durationSec, int regenAmp, int resAmp) {
        target.setHealth(Math.min(getMaxHealth(target), target.getHealth() + instantHeal));
        target.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, durationSec * 20, regenAmp));
        target.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, durationSec * 20, resAmp));
    }

    private boolean castVoltArc(Player player, ConfigurationSection sec, double powerMult) {
        double range = sec.getDouble("range", 8.5);
        int slowSec = sec.getInt("slow-seconds", 2);
        double damage = sec.getDouble("damage", 4.5) * powerMult;
        int particles = sec.getInt("particles", 30);

        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        World world = player.getWorld();
        for (int i = 1; i <= 8; i++) {
            Location point = eye.clone().add(dir.clone().multiply(i * (range / 8.0)));
            world.spawnParticle(Particle.ELECTRIC_SPARK, point, Math.max(3, particles / 8), 0.25, 0.25, 0.25, 0.08);
        }
        world.playSound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.6f, 1.6f);

        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (!protectionChecker.canAffectHostile(player, entity)) {
                continue;
            }
            Vector toEntity = entity.getLocation().toVector().subtract(player.getLocation().toVector());
            if (toEntity.lengthSquared() < 0.01 || toEntity.normalize().dot(dir) > 0.45) {
                LivingEntity target = (LivingEntity) entity;
                target.damage(damage, player);
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slowSec * 20, 1));
                world.spawnParticle(Particle.ELECTRIC_SPARK, target.getLocation().add(0, 1.0, 0), 15, 0.3, 0.4, 0.3, 0.1);
            }
        }
        return true;
    }

    private boolean castVoltStorm(Player player, ConfigurationSection sec, double powerMult) {
        double range = sec.getDouble("range", 7.0);
        int strikeCount = Math.min(5, Math.max(1, sec.getInt("strike-count", 3)));
        double damage = sec.getDouble("damage", 8.0) * powerMult;
        int particles = sec.getInt("particles", 65);

        Location origin = player.getLocation();
        World world = player.getWorld();
        spawnRingParticles(world, origin.clone().add(0, 0.5, 0), Particle.ELECTRIC_SPARK, range, particles);
        world.playSound(origin, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.9f, 1.25f);

        for (int i = 0; i < strikeCount; i++) {
            final int strikeIdx = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                double angle = (2 * Math.PI / strikeCount) * strikeIdx;
                Location strikeLoc = origin.clone().add(Math.cos(angle) * (range * 0.5), 0, Math.sin(angle) * (range * 0.5));
                if (!protectionChecker.isInSafeZone(strikeLoc)) {
                    world.strikeLightningEffect(strikeLoc);
                }
                if (strikeIdx == 0) {
                    for (Entity entity : origin.getNearbyEntities(range, range, range)) {
                        if (protectionChecker.canAffectHostile(player, entity)) {
                            ((LivingEntity) entity).damage(damage, player);
                        }
                    }
                }
            }, i * 6L);
        }
        return true;
    }

    private boolean castUmbraCloak(Player player, ConfigurationSection sec, double powerMult) {
        int durationSec = (int) Math.round(sec.getInt("duration-seconds", 5) * Math.min(1.25, powerMult));
        int speedAmp = sec.getInt("speed-amplifier", 0);
        int particles = sec.getInt("particles", 25);

        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, durationSec * 20, 0, false, false, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, durationSec * 20, speedAmp, false, false, true));
        player.getWorld().spawnParticle(Particle.SQUID_INK, player.getLocation().add(0, 1.0, 0), particles, 0.45, 0.6, 0.45, 0.03);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 0.9f, 0.7f);
        return true;
    }

    private boolean castUmbraRift(Player player, ConfigurationSection sec) {
        double maxRange = Math.min(20.0, sec.getDouble("max-range", 14.0));
        int particles = sec.getInt("particles", 55);

        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        World world = player.getWorld();

        RayTraceResult hit = world.rayTraceBlocks(eye, dir, maxRange);
        Location dest;
        if (hit != null && hit.getHitPosition() != null) {
            dest = hit.getHitPosition().toLocation(world).subtract(dir.clone().multiply(0.9));
        } else {
            dest = eye.clone().add(dir.clone().multiply(maxRange));
        }

        dest.setYaw(player.getLocation().getYaw());
        dest.setPitch(player.getLocation().getPitch());

        Location safeDest = findSafeTeleportLocation(dest);
        if (safeDest == null || protectionChecker.isInSafeZone(safeDest)) {
            configManager.send(player, "ability.invalid-target");
            return false;
        }

        world.spawnParticle(Particle.PORTAL, player.getLocation().add(0, 1.0, 0), particles, 0.4, 0.6, 0.4, 0.15);
        world.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 0.85f);
        player.teleport(safeDest);
        world.spawnParticle(Particle.PORTAL, safeDest.clone().add(0, 1.0, 0), particles, 0.4, 0.6, 0.4, 0.15);
        world.playSound(safeDest, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.15f);
        return true;
    }

    private Location findSafeTeleportLocation(Location candidate) {
        World world = candidate.getWorld();
        if (world == null) {
            return null;
        }
        for (int dy = 0; dy <= 2; dy++) {
            Location check = candidate.clone().add(0, dy, 0);
            Block feet = check.getBlock();
            Block head = check.clone().add(0, 1, 0).getBlock();
            if (!feet.getType().isSolid() && !head.getType().isSolid() && feet.getType() != Material.LAVA) {
                return check;
            }
        }
        return null;
    }

    private boolean castSolisPulse(Player player, ConfigurationSection sec, double powerMult) {
        double range = sec.getDouble("range", 6.5);
        int blindSec = sec.getInt("blindness-seconds", 3);
        int glowSec = sec.getInt("glowing-seconds", 5);
        double knockback = sec.getDouble("knockback", 0.65);
        double damage = sec.getDouble("damage", 3.0) * powerMult;
        int particles = sec.getInt("particles", 34);

        Location center = player.getLocation().add(0, 1.0, 0);
        World world = player.getWorld();
        spawnRingParticles(world, center, Particle.END_ROD, range * 0.85, particles);
        world.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.3f, 1.25f);

        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (!protectionChecker.canAffectHostile(player, entity)) {
                continue;
            }
            LivingEntity target = (LivingEntity) entity;
            target.damage(damage, player);
            target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, blindSec * 20, 0));
            target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, glowSec * 20, 0));
            Vector push = target.getLocation().toVector().subtract(center.toVector()).normalize().multiply(knockback).setY(0.25);
            target.setVelocity(push);
        }
        return true;
    }

    private boolean castSolisAura(Player player, ConfigurationSection sec, double powerMult) {
        double range = sec.getDouble("range", 7.0);
        int durationSec = (int) Math.round(sec.getInt("duration-seconds", 8) * Math.min(1.25, powerMult));
        int absAmp = sec.getInt("absorption-amplifier", 1);
        int regenAmp = sec.getInt("regeneration-amplifier", 0);
        int particles = sec.getInt("particles", 70);

        Location center = player.getLocation().add(0, 0.8, 0);
        World world = player.getWorld();
        spawnRingParticles(world, center, Particle.END_ROD, range, particles);
        world.playSound(center, Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.3f);

        applySunAura(player, durationSec, absAmp, regenAmp);
        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (entity instanceof Player ally && !ally.getUniqueId().equals(player.getUniqueId())
                    && protectionChecker.isAlly(player, ally)) {
                applySunAura(ally, durationSec, absAmp, regenAmp);
            }
        }
        return true;
    }

    private void applySunAura(Player target, int durationSec, int absAmp, int regenAmp) {
        target.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, durationSec * 20, absAmp));
        target.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, durationSec * 20, regenAmp));
    }

    private void spawnRingParticles(World world, Location center, Particle particle, double radius, int count) {
        int points = Math.max(12, count);
        for (int i = 0; i < points; i++) {
            double angle = (2 * Math.PI * i) / points;
            Location point = center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            world.spawnParticle(particle, point, 1, 0.05, 0.1, 0.05, 0.01);
        }
    }

    public ConfigurationSection getAbilitySection(ArtifactType type, AbilitySlot slot) {
        return configManager.getAbilitiesConfig()
                .getConfigurationSection("artifacts." + type.name() + "." + slot.getConfigKey());
    }

    private boolean isNatureBlock(Material material) {
        return material == Material.GRASS_BLOCK
                || material == Material.MOSS_BLOCK
                || material == Material.DIRT
                || material == Material.PODZOL
                || material.name().endsWith("_LEAVES");
    }

    private double getMaxHealth(Player player) {
        var attr = player.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        return attr != null ? attr.getValue() : 20.0;
    }
}
