package de.aethersmp.core.playerdata;

import de.aethersmp.core.AetherSMP;
import de.aethersmp.core.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Verwaltet den In-Memory-Cache aktiver Spielerprofile sowie deren persistente Speicherung.
 */
public final class PlayerDataManager {

    private final AetherSMP plugin;
    private final ConfigManager configManager;
    private PlayerDataStorage storage;
    private final Map<UUID, PlayerProfile> cache = new ConcurrentHashMap<>();

    public PlayerDataManager(AetherSMP plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
    }

    public void initialize() {
        double startEnergy = configManager.getMainConfig().getDouble("energy.starting-energy", 50.0);
        boolean defaultBossBar = configManager.getMainConfig().getBoolean("energy.display.bossbar-enabled-by-default", false);
        String type = configManager.getMainConfig().getString("storage.type", "sqlite").toLowerCase();

        if ("yaml".equals(type)) {
            this.storage = new YamlPlayerDataStorage(new File(plugin.getDataFolder(), "playerdata"), startEnergy, defaultBossBar);
        } else {
            String sqliteName = configManager.getMainConfig().getString("storage.sqlite-file", "aether_data.db");
            this.storage = new SqlitePlayerDataStorage(new File(plugin.getDataFolder(), sqliteName), startEnergy, defaultBossBar);
        }

        try {
            this.storage.init();
            plugin.getLogger().info("Datenspeicherung initialisiert (" + type.toUpperCase() + ").");
        } catch (Exception ex) {
            plugin.getLogger().warning("SQLite-Initialisierung fehlgeschlagen (" + ex.getMessage() + "), wechsle auf YAML-Speicherung.");
            this.storage = new YamlPlayerDataStorage(new File(plugin.getDataFolder(), "playerdata"), startEnergy, defaultBossBar);
            try {
                this.storage.init();
            } catch (Exception ignored) {
            }
        }
    }

    public PlayerProfile loadOrCreate(Player player) {
        return loadOrCreate(player.getUniqueId(), player.getName());
    }

    public PlayerProfile loadOrCreate(UUID uuid, String name) {
        PlayerProfile existing = cache.get(uuid);
        if (existing != null) {
            existing.setLastKnownName(name);
            return existing;
        }
        double startEnergy = configManager.getMainConfig().getDouble("energy.starting-energy", 50.0);
        boolean defaultBossBar = configManager.getMainConfig().getBoolean("energy.display.bossbar-enabled-by-default", false);
        try {
            Optional<PlayerProfile> loaded = storage.load(uuid);
            PlayerProfile profile = loaded.orElseGet(() -> new PlayerProfile(uuid, name, startEnergy, defaultBossBar));
            profile.setLastKnownName(name);
            cache.put(uuid, profile);
            return profile;
        } catch (Exception ex) {
            plugin.getLogger().severe("Konnte Spielerdaten für " + uuid + " nicht laden: " + ex.getMessage());
            PlayerProfile fallback = new PlayerProfile(uuid, name, startEnergy, defaultBossBar);
            cache.put(uuid, fallback);
            return fallback;
        }
    }

    public Optional<PlayerProfile> getCached(UUID uuid) {
        return Optional.ofNullable(cache.get(uuid));
    }

    public PlayerProfile getProfile(Player player) {
        return loadOrCreate(player);
    }

    public void saveAndUnload(UUID uuid) {
        PlayerProfile profile = cache.remove(uuid);
        if (profile != null) {
            saveSync(profile);
        }
    }

    public void saveSync(PlayerProfile profile) {
        try {
            storage.save(profile);
        } catch (Exception ex) {
            plugin.getLogger().severe("Fehler beim Speichern von " + profile.getUuid() + ": " + ex.getMessage());
        }
    }

    public void saveAllDirtySync() {
        for (PlayerProfile profile : cache.values()) {
            if (profile.isDirty()) {
                saveSync(profile);
            }
        }
    }

    public void saveAllDirtyAsync() {
        List<PlayerProfile> dirtyProfiles = new ArrayList<>();
        for (PlayerProfile profile : cache.values()) {
            if (profile.isDirty()) {
                dirtyProfiles.add(profile);
            }
        }
        if (dirtyProfiles.isEmpty()) {
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            for (PlayerProfile profile : dirtyProfiles) {
                saveSync(profile);
            }
        });
    }

    public List<PlayerDataStorage.EnergyLeaderboardEntry> getTopEnergy(int limit) {
        // Aktualisiere zuerst die Cache-Werte in der Ansicht
        saveAllDirtySync();
        try {
            return storage.getTopEnergy(limit);
        } catch (Exception ex) {
            plugin.getLogger().warning("Konnte Top-Energie nicht abfragen: " + ex.getMessage());
            return cache.values().stream()
                    .sorted(Comparator.comparingDouble(PlayerProfile::getEnergy).reversed())
                    .limit(limit)
                    .map(p -> new PlayerDataStorage.EnergyLeaderboardEntry(
                            p.getUuid(), p.getLastKnownName(), p.getEnergy(), p.getLevel()))
                    .toList();
        }
    }

    public void shutdown() {
        saveAllDirtySync();
        if (storage != null) {
            storage.close();
        }
        cache.clear();
    }
}
