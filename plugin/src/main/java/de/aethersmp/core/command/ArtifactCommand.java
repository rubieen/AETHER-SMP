package de.aethersmp.core.command;

import de.aethersmp.core.artifact.ArtifactManager;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.gui.GuiManager;
import de.aethersmp.core.playerdata.PlayerDataManager;
import de.aethersmp.core.playerdata.PlayerProfile;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Befehlsausführung für /gem bzw. /artifact [info|select|abilities|upgrade].
 */
public final class ArtifactCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("info", "select", "abilities", "upgrade");

    private final ConfigManager configManager;
    private final PlayerDataManager playerDataManager;
    private final ArtifactManager artifactManager;
    private final GuiManager guiManager;

    public ArtifactCommand(
            ConfigManager configManager,
            PlayerDataManager playerDataManager,
            ArtifactManager artifactManager,
            GuiManager guiManager
    ) {
        this.configManager = configManager;
        this.playerDataManager = playerDataManager;
        this.artifactManager = artifactManager;
        this.guiManager = guiManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            configManager.send(sender, "general.player-only");
            return true;
        }
        if (!player.hasPermission("aether.player")) {
            configManager.send(player, "general.no-permission");
            return true;
        }

        if (args.length == 0) {
            guiManager.openMainMenu(player);
            return true;
        }

        String sub = args[0].toLowerCase();
        PlayerProfile profile = playerDataManager.getProfile(player);
        switch (sub) {
            case "info" -> guiManager.openInfoMenu(player);
            case "select" -> {
                ArtifactManager.SelectionMode mode = artifactManager.getSelectionMode();
                if (!profile.hasArtifact() && mode == ArtifactManager.SelectionMode.ADMIN_ONLY) {
                    configManager.send(player, "general.no-permission");
                    return true;
                }
                if (mode == ArtifactManager.SelectionMode.RANDOM_ON_FIRST_JOIN) {
                    artifactManager.rerollRandomArtifact(player);
                    return true;
                }
                if (profile.hasArtifact() && !configManager.getMainConfig().getBoolean("selection.allow-switch", false)) {
                    configManager.send(player, "artifact.switch-disabled");
                    return true;
                }
                guiManager.openSelectionMenu(player);
            }
            case "abilities" -> {
                if (!profile.hasArtifact()) {
                    configManager.send(player, "artifact.none-selected");
                    return true;
                }
                guiManager.openAbilitiesMenu(player);
            }
            case "upgrade" -> {
                if (!profile.hasArtifact()) {
                    configManager.send(player, "artifact.none-selected");
                    return true;
                }
                guiManager.openUpgradeMenu(player);
            }
            default -> guiManager.openMainMenu(player);
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            return SUBCOMMANDS.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        return List.of();
    }
}
