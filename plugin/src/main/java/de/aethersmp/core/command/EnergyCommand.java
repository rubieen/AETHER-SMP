package de.aethersmp.core.command;

import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.energy.EnergyManager;
import de.aethersmp.core.playerdata.PlayerDataManager;
import de.aethersmp.core.playerdata.PlayerDataStorage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Befehlsausführung für /energy [top|bar].
 */
public final class EnergyCommand implements CommandExecutor, TabCompleter {

    private final ConfigManager configManager;
    private final EnergyManager energyManager;
    private final PlayerDataManager playerDataManager;

    public EnergyCommand(ConfigManager configManager, EnergyManager energyManager, PlayerDataManager playerDataManager) {
        this.configManager = configManager;
        this.energyManager = energyManager;
        this.playerDataManager = playerDataManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("aether.player")) {
            configManager.send(sender, "general.no-permission");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("top")) {
            List<PlayerDataStorage.EnergyLeaderboardEntry> top = playerDataManager.getTopEnergy(10);
            sender.sendMessage(configManager.parse("<gradient:#63E6FF:#D9C589><bold>=== AETHER ENERGIE RANGLISTE ===</bold></gradient>"));
            if (top.isEmpty()) {
                sender.sendMessage(configManager.parse("<gray>Noch keine Einträge vorhanden."));
                return true;
            }
            for (int i = 0; i < top.size(); i++) {
                PlayerDataStorage.EnergyLeaderboardEntry entry = top.get(i);
                sender.sendMessage(configManager.parse(
                        "<gold>#" + (i + 1) + " <white>" + entry.playerName()
                                + " <dark_gray>- <aqua>" + String.format("%.0f", entry.energy()) + " Energie"
                                + " <dark_gray>(<gray>Stufe " + entry.level() + "<dark_gray>)"
                ));
            }
            return true;
        }

        if (!(sender instanceof Player player)) {
            configManager.send(sender, "general.player-only");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("bar")) {
            energyManager.toggleBossBar(player);
            return true;
        }

        configManager.send(player, "energy.status", Map.of(
                "current", String.format("%.0f", energyManager.getEnergy(player)),
                "max", String.format("%.0f", energyManager.getMaxEnergy())
        ));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("top", "bar").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        return List.of();
    }
}
