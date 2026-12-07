package de.aethersmp.core.listener;

import de.aethersmp.core.AetherSMP;
import de.aethersmp.core.ability.AbilityManager;
import de.aethersmp.core.artifact.ArtifactDefinition;
import de.aethersmp.core.artifact.ArtifactManager;
import de.aethersmp.core.artifact.ArtifactType;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.energy.EnergyManager;
import de.aethersmp.core.gui.GuiManager;
import de.aethersmp.core.item.ItemManager;
import de.aethersmp.core.leveling.LevelRequirement;
import de.aethersmp.core.leveling.LevelingManager;
import de.aethersmp.core.playerdata.PlayerDataManager;
import de.aethersmp.core.playerdata.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HexFormat;

/**
 * Verwaltet Join-, Quit- und Respawn-Lebenszyklus inklusive zufälliger Erstvergabe von Gems,
 * Datensynchronisation und optionaler Resourcepack-Auslieferung.
 */
public final class PlayerConnectionListener implements Listener {

    private final AetherSMP plugin;
    private final ConfigManager configManager;
    private final PlayerDataManager playerDataManager;
    private final ArtifactManager artifactManager;
    private final LevelingManager levelingManager;
    private final EnergyManager energyManager;
    private final AbilityManager abilityManager;
    private final ItemManager itemManager;
    private final GuiManager guiManager;

    public PlayerConnectionListener(
            AetherSMP plugin,
            ConfigManager configManager,
            PlayerDataManager playerDataManager,
            ArtifactManager artifactManager,
            LevelingManager levelingManager,
            EnergyManager energyManager,
            AbilityManager abilityManager,
            ItemManager itemManager,
            GuiManager guiManager
    ) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.playerDataManager = playerDataManager;
        this.artifactManager = artifactManager;
        this.levelingManager = levelingManager;
        this.energyManager = energyManager;
        this.abilityManager = abilityManager;
        this.itemManager = itemManager;
        this.guiManager = guiManager;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        PlayerProfile profile = playerDataManager.loadOrCreate(player);

        sanitizeInventory(player);

        if (profile.hasArtifact()) {
            ArtifactDefinition def = artifactManager.getDefinition(profile.getArtifact());
            LevelRequirement req = levelingManager.getRequirement(profile.getLevel());
            itemManager.syncOrGiveArtifactItem(player, def, profile.getLevel(), req.title());
            if (profile.isBossBarEnabled()) {
                energyManager.updateBossBar(player, profile);
            }
            if (profile.getArtifact() == ArtifactType.DASH) {
                abilityManager.syncDashDoubleJumpState(player);
            }
        } else {
            ArtifactManager.SelectionMode mode = artifactManager.getSelectionMode();
            if (mode == ArtifactManager.SelectionMode.RANDOM_ON_FIRST_JOIN) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline() && !playerDataManager.getProfile(player).hasArtifact()) {
                        artifactManager.assignRandomArtifact(player);
                    }
                }, 10L);
            } else if (mode == ArtifactManager.SelectionMode.FIRST_JOIN_GUI) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline() && !playerDataManager.getProfile(player).hasArtifact()) {
                        guiManager.openSelectionMenu(player);
                    }
                }, 20L);
            }
        }

        sendConfiguredResourcePack(player);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        abilityManager.cleanupPlayer(player);
        energyManager.cleanupPlayer(player);
        playerDataManager.saveAndUnload(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (profile.hasArtifact()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && profile.hasArtifact()) {
                    ArtifactDefinition def = artifactManager.getDefinition(profile.getArtifact());
                    LevelRequirement req = levelingManager.getRequirement(profile.getLevel());
                    itemManager.syncOrGiveArtifactItem(player, def, profile.getLevel(), req.title());
                    if (profile.getArtifact() == ArtifactType.DASH) {
                        abilityManager.syncDashDoubleJumpState(player);
                    }
                }
            }, 2L);
        }
    }

    private void sanitizeInventory(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (itemManager.isForgedAetherItem(contents[i])) {
                player.getInventory().setItem(i, null);
                configManager.send(player, "item.forged-removed");
            }
        }
    }

    private void sendConfiguredResourcePack(Player player) {
        if (!configManager.getMainConfig().getBoolean("resourcepack.enabled", false)) {
            return;
        }
        String url = configManager.getMainConfig().getString("resourcepack.url", "");
        if (url == null || url.isBlank()) {
            return;
        }
        String sha1 = configManager.getMainConfig().getString("resourcepack.sha1", "");
        boolean required = configManager.getMainConfig().getBoolean("resourcepack.required", false);
        String promptRaw = configManager.getMainConfig().getString("resourcepack.prompt", "AetherSMP Resourcepack");
        byte[] hash = null;
        if (sha1 != null && sha1.length() == 40) {
            try {
                hash = HexFormat.of().parseHex(sha1);
            } catch (IllegalArgumentException ignored) {
            }
        }
        player.setResourcePack(url, hash, configManager.parse(promptRaw), required);
    }
}
