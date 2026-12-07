package de.aethersmp.core.command;

import de.aethersmp.core.AetherSMP;
import de.aethersmp.core.artifact.ArtifactDefinition;
import de.aethersmp.core.artifact.ArtifactManager;
import de.aethersmp.core.artifact.ArtifactType;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.energy.EnergyManager;
import de.aethersmp.core.event.EventManager;
import de.aethersmp.core.event.EventType;
import de.aethersmp.core.gui.GuiManager;
import de.aethersmp.core.item.AetherItemType;
import de.aethersmp.core.item.ItemManager;
import de.aethersmp.core.leveling.LevelRequirement;
import de.aethersmp.core.leveling.LevelingManager;
import de.aethersmp.core.playerdata.PlayerDataManager;
import de.aethersmp.core.playerdata.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Befehlsausführung für /aether <quests|stats|admin ...>.
 */
public final class AetherCommand implements CommandExecutor, TabCompleter {

    private final AetherSMP plugin;
    private final ConfigManager configManager;
    private final PlayerDataManager playerDataManager;
    private final ArtifactManager artifactManager;
    private final EnergyManager energyManager;
    private final LevelingManager levelingManager;
    private final ItemManager itemManager;
    private final GuiManager guiManager;
    private final EventManager eventManager;

    public AetherCommand(
            AetherSMP plugin,
            ConfigManager configManager,
            PlayerDataManager playerDataManager,
            ArtifactManager artifactManager,
            EnergyManager energyManager,
            LevelingManager levelingManager,
            ItemManager itemManager,
            GuiManager guiManager,
            EventManager eventManager
    ) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.playerDataManager = playerDataManager;
        this.artifactManager = artifactManager;
        this.energyManager = energyManager;
        this.levelingManager = levelingManager;
        this.itemManager = itemManager;
        this.guiManager = guiManager;
        this.eventManager = eventManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String root = args[0].toLowerCase();
        switch (root) {
            case "quests" -> {
                if (!(sender instanceof Player player)) {
                    configManager.send(sender, "general.player-only");
                    return true;
                }
                if (!player.hasPermission("aether.player")) {
                    configManager.send(player, "general.no-permission");
                    return true;
                }
                guiManager.openQuestsMenu(player);
                return true;
            }
            case "stats" -> {
                if (!(sender instanceof Player player)) {
                    configManager.send(sender, "general.player-only");
                    return true;
                }
                if (!player.hasPermission("aether.player")) {
                    configManager.send(player, "general.no-permission");
                    return true;
                }
                sendStats(player);
                return true;
            }
            case "admin" -> {
                handleAdmin(sender, args);
                return true;
            }
            default -> {
                sendHelp(sender);
                return true;
            }
        }
    }

    private void sendStats(Player player) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        player.sendMessage(configManager.parse("<gradient:#63E6FF:#D9C589><bold>=== DEINE AETHER GEM-STATISTIK ===</bold></gradient>"));
        if (profile.hasArtifact()) {
            ArtifactDefinition def = artifactManager.getDefinition(profile.getArtifact());
            LevelRequirement req = levelingManager.getRequirement(profile.getLevel());
            player.sendMessage(configManager.parse("<gray>Gem: <gold>" + def.displayName() + " <dark_gray>(" + def.element() + ")"));
            player.sendMessage(configManager.parse("<gray>Stufe: <gold>" + profile.getLevel() + " – " + req.title()));
        } else {
            player.sendMessage(configManager.parse("<gray>Gem: <red>Noch keiner zugewiesen"));
        }
        double nextTarget = profile.getLevel() < 5
                ? levelingManager.getRequirement(profile.getLevel() + 1).requiredXp()
                : energyManager.getMaxEnergy();
        player.sendMessage(configManager.parse("<gray>Gem-Energie (Level): <aqua>" + String.format("%.0f", profile.getEnergy())
                + "<dark_gray>/<white>" + String.format("%.0f", nextTarget)));
        player.sendMessage(configManager.parse("<gray>Abgeschlossene Quests: <green>" + profile.getCompletedQuests().size()));
        player.sendMessage(configManager.parse("<gray>Entdeckte Biome: <yellow>" + profile.getDiscoveredBiomes().size()));
    }

    private void handleAdmin(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendAdminHelp(sender);
            return;
        }
        String sub = args[1].toLowerCase();
        switch (sub) {
            case "reload" -> {
                if (!hasAdminPerm(sender, "aether.admin.reload")) return;
                plugin.reloadPluginSystems();
                configManager.send(sender, "general.reloaded");
            }
            case "give" -> {
                if (!hasAdminPerm(sender, "aether.admin.give")) return;
                if (args.length < 4) {
                    sender.sendMessage(configManager.parse("<red>Nutzung: /aether admin give <Spieler> <Gem|RANDOM>"));
                    return;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    configManager.send(sender, "general.player-not-found", Map.of("player", args[2]));
                    return;
                }
                if (args[3].equalsIgnoreCase("random")) {
                    ArtifactType rolled = artifactManager.assignRandomArtifact(target);
                    configManager.send(sender, "artifact.given-admin", Map.of(
                            "player", target.getName(),
                            "artifact", artifactManager.getDefinition(rolled).displayName()
                    ));
                    return;
                }
                Optional<ArtifactType> typeOpt = ArtifactType.fromString(args[3]);
                if (typeOpt.isEmpty()) {
                    configManager.send(sender, "artifact.invalid-type");
                    return;
                }
                artifactManager.giveArtifactByAdmin(target, typeOpt.get());
                configManager.send(sender, "artifact.given-admin", Map.of(
                        "player", target.getName(),
                        "artifact", artifactManager.getDefinition(typeOpt.get()).displayName()
                ));
            }
            case "giveitem" -> {
                if (!hasAdminPerm(sender, "aether.admin.give")) return;
                if (args.length < 4) {
                    sender.sendMessage(configManager.parse("<red>Nutzung: /aether admin giveitem <Spieler> <Item> [Menge]"));
                    return;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    configManager.send(sender, "general.player-not-found", Map.of("player", args[2]));
                    return;
                }
                Optional<AetherItemType> itemOpt = AetherItemType.fromId(args[3]);
                if (itemOpt.isEmpty() || itemOpt.get().isArtifactItem()) {
                    sender.sendMessage(configManager.parse("<red>Unbekanntes Material. Gültig: aether_shard, ancient_rune, energy_core, relic_fragment"));
                    return;
                }
                int amount = 1;
                if (args.length >= 5) {
                    try {
                        amount = Math.max(1, Integer.parseInt(args[4]));
                    } catch (NumberFormatException ex) {
                        configManager.send(sender, "general.invalid-number");
                        return;
                    }
                }
                ItemStack stack = itemManager.createMaterialItem(itemOpt.get(), amount);
                target.getInventory().addItem(stack);
                sender.sendMessage(configManager.parse("<green>" + amount + "x " + itemOpt.get().getDisplayName() + " an " + target.getName() + " vergeben."));
            }
            case "setenergy", "addenergy" -> {
                if (!hasAdminPerm(sender, "aether.admin.energy")) return;
                if (args.length < 4) {
                    sender.sendMessage(configManager.parse("<red>Nutzung: /aether admin " + sub + " <Spieler> <Menge>"));
                    return;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    configManager.send(sender, "general.player-not-found", Map.of("player", args[2]));
                    return;
                }
                double amount;
                try {
                    amount = Double.parseDouble(args[3]);
                } catch (NumberFormatException ex) {
                    configManager.send(sender, "general.invalid-number");
                    return;
                }
                if (sub.equals("setenergy")) {
                    energyManager.setEnergy(target, amount);
                    configManager.send(sender, "energy.set-admin", Map.of(
                            "player", target.getName(),
                            "amount", String.format("%.0f", energyManager.getEnergy(target))
                    ));
                } else {
                    energyManager.addEnergy(target, amount);
                    configManager.send(sender, "energy.add-admin", Map.of(
                            "player", target.getName(),
                            "amount", String.format("%.0f", amount)
                    ));
                }
            }
            case "setlevel" -> {
                if (!hasAdminPerm(sender, "aether.admin.level")) return;
                if (args.length < 4) {
                    sender.sendMessage(configManager.parse("<red>Nutzung: /aether admin setlevel <Spieler> <1-5>"));
                    return;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    configManager.send(sender, "general.player-not-found", Map.of("player", args[2]));
                    return;
                }
                int level;
                try {
                    level = Integer.parseInt(args[3]);
                } catch (NumberFormatException ex) {
                    configManager.send(sender, "general.invalid-number");
                    return;
                }
                levelingManager.setLevelAdmin(target, level);
                configManager.send(sender, "leveling.set-admin", Map.of(
                        "player", target.getName(),
                        "level", String.valueOf(Math.max(1, Math.min(5, level)))
                ));
            }
            case "reset" -> {
                if (!hasAdminPerm(sender, "aether.admin.reset")) return;
                if (args.length < 3) {
                    sender.sendMessage(configManager.parse("<red>Nutzung: /aether admin reset <Spieler>"));
                    return;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    configManager.send(sender, "general.player-not-found", Map.of("player", args[2]));
                    return;
                }
                artifactManager.resetPlayer(target);
                configManager.send(sender, "artifact.reset-admin", Map.of("player", target.getName()));
            }
            case "event" -> {
                if (!hasAdminPerm(sender, "aether.admin.event")) return;
                if (args.length >= 3 && args[2].equalsIgnoreCase("stop")) {
                    if (!eventManager.isEventActive()) {
                        configManager.send(sender, "event.none-running");
                        return;
                    }
                    eventManager.endEvent(false);
                    return;
                }
                if (args.length < 4 || !args[2].equalsIgnoreCase("start")) {
                    sender.sendMessage(configManager.parse("<red>Nutzung: /aether admin event <start <Event>|stop>"));
                    return;
                }
                Optional<EventType> eventOpt = EventType.fromString(args[3]);
                if (eventOpt.isEmpty()) {
                    sender.sendMessage(configManager.parse("<red>Unbekanntes Event. Gültig: AETHER_INVASION, CRYSTAL_RUSH, ANCIENT_TEMPLE, AETHER_BOSS, ARTIFACT_TOURNAMENT"));
                    return;
                }
                var origin = (sender instanceof Player p) ? p.getLocation() : null;
                eventManager.startEvent(eventOpt.get(), origin, sender);
            }
            default -> sendAdminHelp(sender);
        }
    }

    private boolean hasAdminPerm(CommandSender sender, String specificPerm) {
        if (sender.hasPermission("aether.admin") || sender.hasPermission(specificPerm)) {
            return true;
        }
        configManager.send(sender, "general.no-permission");
        return false;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(configManager.parse("<gradient:#63E6FF:#D9C589><bold>=== AETHER SMP BEFEHLE ===</bold></gradient>"));
        sender.sendMessage(configManager.parse("<aqua>/gem <dark_gray>(oder /artifact) <dark_gray>- <gray>Gem-Hauptmenü öffnen"));
        sender.sendMessage(configManager.parse("<aqua>/energy [top|bar] <dark_gray>- <gray>Gem-Energie & Rangliste"));
        sender.sendMessage(configManager.parse("<aqua>/aether quests <dark_gray>- <gray>Quests ansehen"));
        sender.sendMessage(configManager.parse("<aqua>/aether stats <dark_gray>- <gray>Eigene Gem-Statistik"));
        if (sender.hasPermission("aether.admin")) {
            sender.sendMessage(configManager.parse("<gold>/aether admin <dark_gray>- <gray>Verwaltung"));
        }
    }

    private void sendAdminHelp(CommandSender sender) {
        sender.sendMessage(configManager.parse("<gold><bold>=== AETHER ADMIN ===</bold>"));
        sender.sendMessage(configManager.parse("<gray>/aether admin give <Spieler> <Gem|RANDOM>"));
        sender.sendMessage(configManager.parse("<gray>/aether admin giveitem <Spieler> <Item> [Menge]"));
        sender.sendMessage(configManager.parse("<gray>/aether admin setenergy <Spieler> <Menge>"));
        sender.sendMessage(configManager.parse("<gray>/aether admin addenergy <Spieler> <Menge>"));
        sender.sendMessage(configManager.parse("<gray>/aether admin setlevel <Spieler> <1-5>"));
        sender.sendMessage(configManager.parse("<gray>/aether admin reset <Spieler>"));
        sender.sendMessage(configManager.parse("<gray>/aether admin event start <Event>"));
        sender.sendMessage(configManager.parse("<gray>/aether admin reload"));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> base = sender.hasPermission("aether.admin")
                    ? List.of("quests", "stats", "admin")
                    : List.of("quests", "stats");
            return base.stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        if (args[0].equalsIgnoreCase("admin") && sender.hasPermission("aether.admin")) {
            if (args.length == 2) {
                return List.of("give", "giveitem", "setenergy", "addenergy", "setlevel", "reset", "reload", "event")
                        .stream().filter(s -> s.startsWith(args[1].toLowerCase())).toList();
            }
            if (args.length == 3) {
                if (args[1].equalsIgnoreCase("event")) {
                    return List.of("start", "stop").stream().filter(s -> s.startsWith(args[2].toLowerCase())).toList();
                }
                return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                        .filter(n -> n.toLowerCase().startsWith(args[2].toLowerCase())).toList();
            }
            if (args.length == 4) {
                if (args[1].equalsIgnoreCase("give")) {
                    List<String> opts = new ArrayList<>();
                    opts.add("RANDOM");
                    Arrays.stream(ArtifactType.values()).map(Enum::name).forEach(opts::add);
                    return opts.stream().filter(s -> s.toLowerCase().startsWith(args[3].toLowerCase())).toList();
                }
                if (args[1].equalsIgnoreCase("giveitem")) {
                    return List.of("aether_shard", "ancient_rune", "energy_core", "relic_fragment")
                            .stream().filter(s -> s.startsWith(args[3].toLowerCase())).toList();
                }
                if (args[1].equalsIgnoreCase("event") && args[2].equalsIgnoreCase("start")) {
                    return Arrays.stream(EventType.values()).map(Enum::name)
                            .filter(s -> s.toLowerCase().startsWith(args[3].toLowerCase())).toList();
                }
            }
        }
        return List.of();
    }
}
