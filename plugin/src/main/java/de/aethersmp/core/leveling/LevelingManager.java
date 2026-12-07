package de.aethersmp.core.leveling;

import de.aethersmp.core.AetherSMP;
import de.aethersmp.core.artifact.ArtifactDefinition;
import de.aethersmp.core.artifact.ArtifactManager;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.item.AetherItemType;
import de.aethersmp.core.item.ItemManager;
import de.aethersmp.core.playerdata.PlayerDataManager;
import de.aethersmp.core.playerdata.PlayerProfile;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Verwaltet Artefakt-XP (getrennt von Minecraft-XP) und das 5-Stufen-Entwicklungssystem.
 */
public final class LevelingManager {

    private final AetherSMP plugin;
    private final ConfigManager configManager;
    private final PlayerDataManager playerDataManager;
    private final ArtifactManager artifactManager;
    private final ItemManager itemManager;

    private final Map<Integer, LevelRequirement> requirements = new HashMap<>();

    public LevelingManager(
            AetherSMP plugin,
            ConfigManager configManager,
            PlayerDataManager playerDataManager,
            ArtifactManager artifactManager,
            ItemManager itemManager
    ) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.playerDataManager = playerDataManager;
        this.artifactManager = artifactManager;
        this.itemManager = itemManager;
    }

    public void loadRequirements() {
        requirements.clear();
        ConfigurationSection levelsSec = configManager.getArtifactsConfig().getConfigurationSection("levels");
        for (int lvl = 1; lvl <= 5; lvl++) {
            ArtifactLevel defaultLvl = ArtifactLevel.fromInt(lvl);
            ConfigurationSection sec = levelsSec != null ? levelsSec.getConfigurationSection(String.valueOf(lvl)) : null;
            String title = sec != null ? sec.getString("title", defaultLvl.getDefaultTitle()) : defaultLvl.getDefaultTitle();
            int xp = sec != null ? sec.getInt("required-xp", lvl * 150) : lvl * 150;
            String summary = sec != null ? sec.getString("summary", "") : "";
            Map<AetherItemType, Integer> materials = new EnumMap<>(AetherItemType.class);
            if (sec != null && sec.isConfigurationSection("materials")) {
                ConfigurationSection matSec = sec.getConfigurationSection("materials");
                if (matSec != null) {
                    for (String key : matSec.getKeys(false)) {
                        Optional<AetherItemType> itemType = AetherItemType.fromId(key);
                        int amt = matSec.getInt(key, 0);
                        if (itemType.isPresent() && amt > 0) {
                            materials.put(itemType.get(), amt);
                        }
                    }
                }
            }
            requirements.put(lvl, new LevelRequirement(lvl, title, xp, materials, summary));
        }
    }

    public LevelRequirement getRequirement(int level) {
        return requirements.getOrDefault(level, new LevelRequirement(level, ArtifactLevel.fromInt(level).getDefaultTitle(), 0, Map.of(), ""));
    }

    public void addArtifactXp(Player player, int amount) {
        if (amount <= 0) {
            return;
        }
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (!profile.hasArtifact()) {
            return;
        }
        profile.addArtifactXp(amount);
    }

    public boolean tryUpgrade(Player player) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (!profile.hasArtifact()) {
            configManager.send(player, "artifact.none-selected");
            return false;
        }
        if (profile.getLevel() >= 5) {
            configManager.send(player, "leveling.already-max");
            return false;
        }

        int nextLevel = profile.getLevel() + 1;
        LevelRequirement req = getRequirement(nextLevel);
        if (profile.getArtifactXp() < req.requiredXp()) {
            int missing = req.requiredXp() - profile.getArtifactXp();
            configManager.send(player, "leveling.missing-xp", Map.of("missing", String.valueOf(missing)));
            return false;
        }

        if (!itemManager.hasMaterials(player, req.requiredMaterials())) {
            String missingList = req.requiredMaterials().entrySet().stream()
                    .map(e -> e.getValue() + "x " + e.getKey().getDisplayName())
                    .collect(Collectors.joining(", "));
            configManager.send(player, "leveling.missing-materials", Map.of("materials", missingList));
            return false;
        }

        itemManager.consumeMaterials(player, req.requiredMaterials());
        profile.setLevel(nextLevel);
        ArtifactDefinition def = artifactManager.getDefinition(profile.getArtifact());
        itemManager.syncOrGiveArtifactItem(player, def, nextLevel, req.title());
        playerDataManager.saveSync(profile);

        configManager.send(player, "leveling.upgraded", Map.of(
                "level", String.valueOf(nextLevel),
                "title", req.title()
        ));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
        player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation().add(0, 1.1, 0), 35, 0.6, 0.7, 0.6, 0.06);
        return true;
    }

    public void setLevelAdmin(Player target, int level) {
        int clamped = Math.max(1, Math.min(5, level));
        PlayerProfile profile = playerDataManager.getProfile(target);
        profile.setLevel(clamped);
        if (profile.hasArtifact()) {
            ArtifactDefinition def = artifactManager.getDefinition(profile.getArtifact());
            LevelRequirement req = getRequirement(clamped);
            itemManager.syncOrGiveArtifactItem(target, def, clamped, req.title());
        }
        playerDataManager.saveSync(profile);
    }
}
