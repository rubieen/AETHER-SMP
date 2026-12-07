package de.aethersmp.core.energy;

import de.aethersmp.core.AetherSMP;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.playerdata.PlayerDataManager;
import de.aethersmp.core.playerdata.PlayerProfile;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Verwaltet Artefakt-Energie (0..maxEnergy), Regeneration, PvP-Anti-Farming
 * sowie übersichtliche Actionbar-/Bossbar-Anzeigen.
 */
public final class EnergyManager {

    private final AetherSMP plugin;
    private final ConfigManager configManager;
    private final PlayerDataManager playerDataManager;

    private final Map<UUID, Long> actionBarHighlightUntil = new ConcurrentHashMap<>();
    private final Map<UUID, BossBar> activeBossBars = new ConcurrentHashMap<>();
    // killerUuid -> (victimUuid -> lastRewardEpochMs)
    private final Map<UUID, Map<UUID, Long>> pvpFarmCooldowns = new ConcurrentHashMap<>();

    private int regenTaskId = -1;

    public EnergyManager(AetherSMP plugin, ConfigManager configManager, PlayerDataManager playerDataManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.playerDataManager = playerDataManager;
    }

    public void startTasks() {
        stopTasks();
        int intervalSec = Math.max(1, configManager.getMainConfig().getInt("energy.regen.interval-seconds", 5));
        long intervalTicks = intervalSec * 20L;
        regenTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
            double regenAmount = configManager.getMainConfig().getDouble("energy.regen.amount", 1.5);
            double max = getMaxEnergy();
            for (Player player : Bukkit.getOnlinePlayers()) {
                PlayerProfile profile = playerDataManager.getProfile(player);
                if (!profile.hasArtifact()) {
                    continue;
                }
                if (profile.getEnergy() < max && regenAmount > 0) {
                    profile.setEnergy(profile.getEnergy() + regenAmount, max);
                }
                if (profile.isBossBarEnabled()) {
                    updateBossBar(player, profile);
                }
            }
        }, intervalTicks, intervalTicks);
    }

    public void stopTasks() {
        if (regenTaskId != -1) {
            Bukkit.getScheduler().cancelTask(regenTaskId);
            regenTaskId = -1;
        }
        for (Map.Entry<UUID, BossBar> entry : activeBossBars.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                player.hideBossBar(entry.getValue());
            }
        }
        activeBossBars.clear();
    }

    public double getMaxEnergy() {
        return Math.max(10.0, configManager.getMainConfig().getDouble("energy.max-energy", 100.0));
    }

    public double getEnergy(Player player) {
        return playerDataManager.getProfile(player).getEnergy();
    }

    public boolean hasEnough(Player player, double required) {
        return getEnergy(player) + 1e-6 >= required;
    }

    public boolean consume(Player player, double amount) {
        if (amount <= 0) {
            return true;
        }
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (profile.getEnergy() + 1e-6 < amount) {
            return false;
        }
        profile.setEnergy(profile.getEnergy() - amount, getMaxEnergy());
        highlightActionBar(player);
        if (profile.isBossBarEnabled()) {
            updateBossBar(player, profile);
        }
        return true;
    }

    /**
     * Fügt Energie hinzu, ohne das Maximum zu überschreiten.
     * Gibt die tatsächlich gutgeschriebene Menge zurück.
     */
    public double addEnergy(Player player, double amount) {
        if (amount <= 0) {
            return 0.0;
        }
        PlayerProfile profile = playerDataManager.getProfile(player);
        double max = getMaxEnergy();
        double before = profile.getEnergy();
        if (before >= max) {
            return 0.0;
        }
        profile.setEnergy(before + amount, max);
        double gained = profile.getEnergy() - before;
        if (gained > 0.01) {
            highlightActionBar(player);
            if (profile.isBossBarEnabled()) {
                updateBossBar(player, profile);
            }
        }
        return gained;
    }

    public void setEnergy(Player player, double amount) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        profile.setEnergy(amount, getMaxEnergy());
        highlightActionBar(player);
        if (profile.isBossBarEnabled()) {
            updateBossBar(player, profile);
        }
    }

    public boolean canRewardPvpEnergy(UUID killerUuid, UUID victimUuid) {
        if (!configManager.getMainConfig().getBoolean("energy.sources.pvp.enabled", false)) {
            return false;
        }
        if (killerUuid.equals(victimUuid)) {
            return false;
        }
        long antiFarmMs = configManager.getMainConfig().getLong("energy.sources.pvp.anti-farm-seconds", 600) * 1000L;
        long now = System.currentTimeMillis();
        Map<UUID, Long> killerMap = pvpFarmCooldowns.computeIfAbsent(killerUuid, k -> new ConcurrentHashMap<>());
        Long last = killerMap.get(victimUuid);
        if (last != null && (now - last) < antiFarmMs) {
            return false;
        }
        killerMap.put(victimUuid, now);
        return true;
    }

    public void highlightActionBar(Player player) {
        int seconds = configManager.getMainConfig().getInt("energy.display.actionbar-on-change-seconds", 4);
        actionBarHighlightUntil.put(player.getUniqueId(), System.currentTimeMillis() + seconds * 1000L);
        sendEnergyActionBar(player);
    }

    public boolean shouldShowActionBar(Player player, boolean holdingArtifact) {
        if (holdingArtifact && configManager.getMainConfig().getBoolean("energy.display.actionbar-on-hold", true)) {
            return true;
        }
        Long until = actionBarHighlightUntil.get(player.getUniqueId());
        return until != null && System.currentTimeMillis() <= until;
    }

    public void sendEnergyActionBar(Player player) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (!profile.hasArtifact()) {
            return;
        }
        double cur = profile.getEnergy();
        double max = getMaxEnergy();
        String bar = buildProgressBar(cur, max, 12, "<aqua>■", "<dark_gray>■");
        Component comp = configManager.parse(
                "<gray>Energie " + bar + " <aqua>" + String.format("%.0f", cur) + "<dark_gray>/<white>" + String.format("%.0f", max)
        );
        player.sendActionBar(comp);
    }

    public void toggleBossBar(Player player) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        boolean next = !profile.isBossBarEnabled();
        profile.setBossBarEnabled(next);
        if (next) {
            updateBossBar(player, profile);
        } else {
            BossBar existing = activeBossBars.remove(player.getUniqueId());
            if (existing != null) {
                player.hideBossBar(existing);
            }
        }
    }

    public void updateBossBar(Player player, PlayerProfile profile) {
        if (!profile.hasArtifact() || !profile.isBossBarEnabled()) {
            BossBar existing = activeBossBars.remove(player.getUniqueId());
            if (existing != null) {
                player.hideBossBar(existing);
            }
            return;
        }
        double max = getMaxEnergy();
        float progress = (float) Math.max(0.0, Math.min(1.0, profile.getEnergy() / max));
        Component title = configManager.parse(
                "<aqua>Aether-Energie: <white>" + String.format("%.0f", profile.getEnergy())
                        + " <dark_gray>/ <gray>" + String.format("%.0f", max)
                        + " <dark_gray>| <gold>Stufe " + profile.getLevel()
        );
        BossBar bar = activeBossBars.computeIfAbsent(player.getUniqueId(), uuid -> {
            BossBar created = BossBar.bossBar(title, progress, BossBar.Color.BLUE, BossBar.Overlay.NOTCHED_10);
            player.showBossBar(created);
            return created;
        });
        bar.name(title);
        bar.progress(progress);
    }

    public void cleanupPlayer(Player player) {
        actionBarHighlightUntil.remove(player.getUniqueId());
        BossBar bar = activeBossBars.remove(player.getUniqueId());
        if (bar != null) {
            player.hideBossBar(bar);
        }
    }

    public static String buildProgressBar(double current, double max, int segments, String filledToken, String emptyToken) {
        double ratio = max <= 0 ? 0.0 : Math.max(0.0, Math.min(1.0, current / max));
        int filled = (int) Math.round(ratio * segments);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < segments; i++) {
            sb.append(i < filled ? filledToken : emptyToken);
        }
        return sb.toString();
    }
}
