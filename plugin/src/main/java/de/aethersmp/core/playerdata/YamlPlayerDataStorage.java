package de.aethersmp.core.playerdata;

import de.aethersmp.core.artifact.ArtifactType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Dateibasierte YAML-Alternative zur Datenspeicherung pro Spieler-UUID.
 */
public final class YamlPlayerDataStorage implements PlayerDataStorage {

    private final File folder;
    private final double defaultStartingEnergy;
    private final boolean defaultBossBar;

    public YamlPlayerDataStorage(File folder, double defaultStartingEnergy, boolean defaultBossBar) {
        this.folder = folder;
        this.defaultStartingEnergy = defaultStartingEnergy;
        this.defaultBossBar = defaultBossBar;
    }

    @Override
    public void init() {
        if (!folder.exists()) {
            folder.mkdirs();
        }
    }

    @Override
    public synchronized Optional<PlayerProfile> load(UUID uuid) {
        File file = new File(folder, uuid + ".yml");
        if (!file.exists()) {
            return Optional.empty();
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        PlayerProfile profile = new PlayerProfile(
                uuid,
                cfg.getString("last-name", "Unknown"),
                defaultStartingEnergy,
                defaultBossBar
        );
        String art = cfg.getString("artifact", "");
        if (!art.isBlank()) {
            ArtifactType.fromString(art).ifPresent(profile::setArtifact);
        }
        profile.setLevel(cfg.getInt("level", 1));
        profile.setArtifactXp(cfg.getInt("artifact-xp", 0));
        profile.setEnergy(cfg.getDouble("energy", defaultStartingEnergy), Double.MAX_VALUE);
        profile.setLastSwitchTimestamp(cfg.getLong("last-switch-ts", 0L));
        profile.setBossBarEnabled(cfg.getBoolean("bossbar-enabled", defaultBossBar));

        ConfigurationSection cdSec = cfg.getConfigurationSection("cooldowns");
        if (cdSec != null) {
            for (String key : cdSec.getKeys(false)) {
                profile.putCooldownRaw(key, cdSec.getLong(key));
            }
        }
        ConfigurationSection qSec = cfg.getConfigurationSection("quest-progress");
        if (qSec != null) {
            for (String key : qSec.getKeys(false)) {
                profile.putQuestProgressRaw(key, qSec.getInt(key));
            }
        }
        for (String completed : cfg.getStringList("completed-quests")) {
            profile.addCompletedQuestRaw(completed);
        }
        for (String biome : cfg.getStringList("discovered-biomes")) {
            profile.addDiscoveredBiomeRaw(biome);
        }
        profile.setDirty(false);
        return Optional.of(profile);
    }

    @Override
    public synchronized void save(PlayerProfile profile) throws Exception {
        File file = new File(folder, profile.getUuid() + ".yml");
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("last-name", profile.getLastKnownName());
        cfg.set("artifact", profile.hasArtifact() ? profile.getArtifact().name() : null);
        cfg.set("level", profile.getLevel());
        cfg.set("artifact-xp", profile.getArtifactXp());
        cfg.set("energy", profile.getEnergy());
        cfg.set("last-switch-ts", profile.getLastSwitchTimestamp());
        cfg.set("bossbar-enabled", profile.isBossBarEnabled());

        long now = System.currentTimeMillis();
        for (Map.Entry<String, Long> e : profile.getAllCooldowns().entrySet()) {
            if (e.getValue() > now) {
                cfg.set("cooldowns." + e.getKey(), e.getValue());
            }
        }
        for (Map.Entry<String, Integer> e : profile.getAllQuestProgress().entrySet()) {
            cfg.set("quest-progress." + e.getKey(), e.getValue());
        }
        cfg.set("completed-quests", new ArrayList<>(profile.getCompletedQuests()));
        cfg.set("discovered-biomes", new ArrayList<>(profile.getDiscoveredBiomes()));
        cfg.save(file);
        profile.setDirty(false);
    }

    @Override
    public synchronized List<EnergyLeaderboardEntry> getTopEnergy(int limit) {
        List<EnergyLeaderboardEntry> all = new ArrayList<>();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return all;
        }
        for (File f : files) {
            try {
                UUID uuid = UUID.fromString(f.getName().replace(".yml", ""));
                load(uuid).ifPresent(p -> all.add(new EnergyLeaderboardEntry(
                        p.getUuid(), p.getLastKnownName(), p.getEnergy(), p.getLevel())));
            } catch (IllegalArgumentException ignored) {
            }
        }
        all.sort(Comparator.comparingDouble(EnergyLeaderboardEntry::energy).reversed());
        return all.subList(0, Math.min(limit, all.size()));
    }

    @Override
    public void close() {
    }
}
