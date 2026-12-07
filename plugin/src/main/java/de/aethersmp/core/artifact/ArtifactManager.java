package de.aethersmp.core.artifact;

import de.aethersmp.core.AetherSMP;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.item.AetherItemType;
import de.aethersmp.core.item.ItemManager;
import de.aethersmp.core.leveling.ArtifactLevel;
import de.aethersmp.core.playerdata.PlayerDataManager;
import de.aethersmp.core.playerdata.PlayerProfile;
import net.kyori.adventure.title.Title;
import org.bukkit.GameMode;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Verwaltet die sieben Aether-Gems, zufällige Erstvergabe, Auswahlregeln und Admin-Vergabe.
 */
public final class ArtifactManager {

    public enum SelectionMode {
        RANDOM_ON_FIRST_JOIN,
        FIRST_JOIN_GUI,
        ADMIN_ONLY
    }

    private final AetherSMP plugin;
    private final ConfigManager configManager;
    private final PlayerDataManager playerDataManager;
    private final ItemManager itemManager;

    private final Map<ArtifactType, ArtifactDefinition> definitions = new EnumMap<>(ArtifactType.class);

    public ArtifactManager(
            AetherSMP plugin,
            ConfigManager configManager,
            PlayerDataManager playerDataManager,
            ItemManager itemManager
    ) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.playerDataManager = playerDataManager;
        this.itemManager = itemManager;
    }

    public void loadDefinitions() {
        definitions.clear();
        ConfigurationSection sec = configManager.getArtifactsConfig().getConfigurationSection("artifacts");
        for (ArtifactType type : ArtifactType.values()) {
            ConfigurationSection aSec = sec != null ? sec.getConfigurationSection(type.name()) : null;
            String displayName = aSec != null ? aSec.getString("display-name", type.name()) : type.name();
            String element = aSec != null ? aSec.getString("element", "Aether") : "Aether";
            String primaryColor = aSec != null ? aSec.getString("primary-color", "#63E6FF") : "#63E6FF";
            String secondaryColor = aSec != null ? aSec.getString("secondary-color", "#D9C589") : "#D9C589";
            String modelId = aSec != null ? aSec.getString("model-id", type.getDefaultModelId()) : type.getDefaultModelId();
            List<String> description = aSec != null ? aSec.getStringList("description") : List.of("Ein uralter Aether-Gem.");
            definitions.put(type, new ArtifactDefinition(type, displayName, element, primaryColor, secondaryColor, modelId, description));
        }
    }

    public ArtifactDefinition getDefinition(ArtifactType type) {
        return definitions.get(type);
    }

    public Collection<ArtifactDefinition> getAllDefinitions() {
        return definitions.values();
    }

    public SelectionMode getSelectionMode() {
        String raw = configManager.getMainConfig().getString("selection.mode", "RANDOM_ON_FIRST_JOIN");
        try {
            return SelectionMode.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return SelectionMode.RANDOM_ON_FIRST_JOIN;
        }
    }

    /**
     * Vergibt beim ersten Beitritt automatisch einen zufälligen Gem.
     */
    public ArtifactType assignRandomArtifact(Player player) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        ArtifactType[] pool = ArtifactType.values();
        ArtifactType rolled = pool[ThreadLocalRandom.current().nextInt(pool.length)];
        assignArtifactInternal(player, profile, rolled, 1);

        ArtifactDefinition def = getDefinition(rolled);
        configManager.send(player, "artifact.random-rolled", Map.of(
                "artifact", def.displayName(),
                "color1", def.primaryColor(),
                "color2", def.secondaryColor()
        ));
        player.showTitle(Title.title(
                configManager.parse("<gradient:" + def.primaryColor() + ":" + def.secondaryColor() + "><bold>" + def.displayName() + "</bold></gradient>"),
                configManager.parse("<gray>Element: <white>" + def.element() + " <dark_gray>| <aqua>Nutze /gem"),
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(600))
        ));
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.15f);
        player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation().add(0, 1.1, 0), 30, 0.5, 0.7, 0.5, 0.05);
        return rolled;
    }

    public boolean rerollRandomArtifact(Player player) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (!profile.hasArtifact()) {
            assignRandomArtifact(player);
            return true;
        }
        if (!canSwitchArtifact(player, profile)) {
            return false;
        }
        ArtifactType current = profile.getArtifact();
        List<ArtifactType> candidates = Arrays.stream(ArtifactType.values())
                .filter(t -> t != current)
                .toList();
        ArtifactType rolled = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
        consumeSwitchCosts(player, profile);
        assignArtifactInternal(player, profile, rolled, 1);

        ArtifactDefinition def = getDefinition(rolled);
        configManager.send(player, "artifact.random-rolled", Map.of(
                "artifact", def.displayName(),
                "color1", def.primaryColor(),
                "color2", def.secondaryColor()
        ));
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.15f);
        return true;
    }

    public boolean selectArtifact(Player player, ArtifactType type) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        ArtifactDefinition def = getDefinition(type);

        if (profile.hasArtifact()) {
            if (profile.getArtifact() == type) {
                configManager.send(player, "artifact.already-selected", Map.of("artifact", def.displayName()));
                return false;
            }
            if (!canSwitchArtifact(player, profile)) {
                return false;
            }
            consumeSwitchCosts(player, profile);
        }

        assignArtifactInternal(player, profile, type, 1);
        configManager.send(player, "artifact.selected", Map.of(
                "artifact", def.displayName(),
                "color1", def.primaryColor(),
                "color2", def.secondaryColor()
        ));
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.15f);
        return true;
    }

    private boolean canSwitchArtifact(Player player, PlayerProfile profile) {
        if (!configManager.getMainConfig().getBoolean("selection.allow-switch", false)) {
            configManager.send(player, "artifact.switch-disabled");
            return false;
        }
        long cooldownHours = configManager.getMainConfig().getLong("selection.switch-cooldown-hours", 72);
        long remainingMs = (profile.getLastSwitchTimestamp() + cooldownHours * 3_600_000L) - System.currentTimeMillis();
        if (remainingMs > 0) {
            long hours = Math.max(1L, remainingMs / 3_600_000L);
            configManager.send(player, "artifact.switch-cooldown", Map.of("time", hours + "h"));
            return false;
        }
        int shardCost = configManager.getMainConfig().getInt("selection.switch-cost-shards", 10);
        if (shardCost > 0 && !itemManager.hasMaterials(player, Map.of(AetherItemType.AETHER_SHARD, shardCost))) {
            configManager.send(player, "artifact.switch-missing-shards", Map.of("amount", String.valueOf(shardCost)));
            return false;
        }
        return true;
    }

    private void consumeSwitchCosts(Player player, PlayerProfile profile) {
        int shardCost = configManager.getMainConfig().getInt("selection.switch-cost-shards", 10);
        if (shardCost > 0) {
            itemManager.consumeMaterials(player, Map.of(AetherItemType.AETHER_SHARD, shardCost));
        }
        profile.setLastSwitchTimestamp(System.currentTimeMillis());
    }

    public void giveArtifactByAdmin(Player target, ArtifactType type) {
        PlayerProfile profile = playerDataManager.getProfile(target);
        int level = Math.max(1, profile.getLevel());
        assignArtifactInternal(target, profile, type, level);
        configManager.send(target, "artifact.received-admin", Map.of("artifact", getDefinition(type).displayName()));
        target.playSound(target.getLocation(), Sound.ITEM_TOTEM_USE, 0.6f, 1.25f);
    }

    public void resetPlayer(Player target) {
        PlayerProfile profile = playerDataManager.getProfile(target);
        double startEnergy = configManager.getMainConfig().getDouble("energy.starting-energy", 0.0);
        profile.resetArtifactData(startEnergy);
        itemManager.removeArtifactItems(target);
        if (target.getGameMode() == GameMode.SURVIVAL || target.getGameMode() == GameMode.ADVENTURE) {
            target.setFlying(false);
            target.setAllowFlight(false);
        }
        playerDataManager.saveSync(profile);
    }

    private void assignArtifactInternal(Player player, PlayerProfile profile, ArtifactType type, int level) {
        if (profile.getArtifact() == ArtifactType.DASH && type != ArtifactType.DASH
                && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
        profile.setArtifact(type);
        profile.setLevel(level);
        ArtifactDefinition def = getDefinition(type);
        String levelTitle = configManager.getArtifactsConfig().getString(
                "levels." + level + ".title", ArtifactLevel.fromInt(level).getDefaultTitle());
        itemManager.syncOrGiveArtifactItem(player, def, level, levelTitle);
        playerDataManager.saveSync(profile);
    }

    public Optional<ArtifactDefinition> getPlayerArtifact(Player player) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (!profile.hasArtifact()) {
            return Optional.empty();
        }
        return Optional.ofNullable(definitions.get(profile.getArtifact()));
    }
}
