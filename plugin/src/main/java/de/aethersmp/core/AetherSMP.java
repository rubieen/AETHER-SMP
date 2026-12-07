package de.aethersmp.core;

import de.aethersmp.core.ability.AbilityManager;
import de.aethersmp.core.ability.ProtectionChecker;
import de.aethersmp.core.artifact.ArtifactManager;
import de.aethersmp.core.command.AetherCommand;
import de.aethersmp.core.command.ArtifactCommand;
import de.aethersmp.core.command.EnergyCommand;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.energy.EnergyManager;
import de.aethersmp.core.event.EventManager;
import de.aethersmp.core.gui.GuiManager;
import de.aethersmp.core.item.ItemManager;
import de.aethersmp.core.leveling.LevelingManager;
import de.aethersmp.core.listener.AbilityInteractListener;
import de.aethersmp.core.listener.GuiListener;
import de.aethersmp.core.listener.ItemProtectionListener;
import de.aethersmp.core.listener.PlayerConnectionListener;
import de.aethersmp.core.listener.ProgressionListener;
import de.aethersmp.core.playerdata.PlayerDataManager;
import de.aethersmp.core.quest.QuestManager;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Hauptklasse des AetherSMP-Plugins für Paper 26.2.
 * Zentraler Einstiegspunkt für Lebenszyklus, Manager, Listener und Befehle.
 */
public final class AetherSMP extends JavaPlugin {

    public static final String TARGET_MINECRAFT_VERSION = "26.2";
    public static final int TARGET_RESOURCE_PACK_FORMAT = 88;
    public static final String RESOURCE_NAMESPACE = "aether";

    private ConfigManager configManager;
    private PlayerDataManager playerDataManager;
    private ItemManager itemManager;
    private ArtifactManager artifactManager;
    private EnergyManager energyManager;
    private LevelingManager levelingManager;
    private ProtectionChecker protectionChecker;
    private AbilityManager abilityManager;
    private QuestManager questManager;
    private EventManager eventManager;
    private GuiManager guiManager;

    private int autosaveTaskId = -1;

    @Override
    public void onEnable() {
        this.configManager = new ConfigManager(this);
        this.configManager.loadAll();

        this.playerDataManager = new PlayerDataManager(this, configManager);
        this.playerDataManager.initialize();

        this.itemManager = new ItemManager(this, configManager);
        this.artifactManager = new ArtifactManager(this, configManager, playerDataManager, itemManager);
        this.energyManager = new EnergyManager(this, configManager, playerDataManager);
        this.levelingManager = new LevelingManager(this, configManager, playerDataManager, artifactManager, itemManager);
        this.protectionChecker = new ProtectionChecker(configManager);
        this.abilityManager = new AbilityManager(this, configManager, playerDataManager, energyManager, itemManager, protectionChecker);
        this.questManager = new QuestManager(this, configManager, playerDataManager, energyManager, levelingManager, itemManager);
        this.eventManager = new EventManager(this, configManager, energyManager, levelingManager, itemManager);
        this.guiManager = new GuiManager(
                configManager,
                playerDataManager,
                artifactManager,
                energyManager,
                levelingManager,
                abilityManager,
                questManager,
                itemManager
        );

        reloadPluginSystems();
        registerListeners();
        registerCommands();
        startAutosaveTask();

        // Falls bereits Spieler online sind (z. B. nach /reload)
        for (Player online : Bukkit.getOnlinePlayers()) {
            playerDataManager.loadOrCreate(online);
        }

        getLogger().info("AetherSMP aktiviert (Zielversion: Paper " + TARGET_MINECRAFT_VERSION + ", Pack-Format: " + TARGET_RESOURCE_PACK_FORMAT + ").");
    }

    public void reloadPluginSystems() {
        configManager.loadAll();
        artifactManager.loadDefinitions();
        levelingManager.loadRequirements();
        protectionChecker.reload();
        questManager.loadQuests();
        energyManager.startTasks();
        abilityManager.startTasks();
        eventManager.startAutoScheduler();
    }

    private void registerListeners() {
        PluginManager pm = Bukkit.getPluginManager();
        pm.registerEvents(new PlayerConnectionListener(
                this, configManager, playerDataManager, artifactManager, levelingManager, energyManager, itemManager, guiManager
        ), this);
        pm.registerEvents(new GuiListener(guiManager, itemManager), this);
        pm.registerEvents(new AbilityInteractListener(configManager, itemManager, abilityManager, energyManager), this);
        pm.registerEvents(new ProgressionListener(configManager, playerDataManager, energyManager, levelingManager, questManager, eventManager), this);
        pm.registerEvents(new ItemProtectionListener(configManager, itemManager), this);
    }

    private void registerCommands() {
        ArtifactCommand artifactCmd = new ArtifactCommand(configManager, playerDataManager, artifactManager, guiManager);
        bindCommand("artifact", artifactCmd, artifactCmd);

        EnergyCommand energyCmd = new EnergyCommand(configManager, energyManager, playerDataManager);
        bindCommand("energy", energyCmd, energyCmd);

        AetherCommand aetherCmd = new AetherCommand(
                this, configManager, playerDataManager, artifactManager, energyManager, levelingManager, itemManager, guiManager, eventManager
        );
        bindCommand("aether", aetherCmd, aetherCmd);
    }

    private void bindCommand(String name, org.bukkit.command.CommandExecutor executor, org.bukkit.command.TabCompleter completer) {
        PluginCommand cmd = getCommand(name);
        if (cmd != null) {
            cmd.setExecutor(executor);
            cmd.setTabCompleter(completer);
        } else {
            getLogger().warning("Befehl /" + name + " ist nicht in plugin.yml registriert.");
        }
    }

    private void startAutosaveTask() {
        if (autosaveTaskId != -1) {
            Bukkit.getScheduler().cancelTask(autosaveTaskId);
        }
        long intervalSec = Math.max(30, configManager.getMainConfig().getLong("storage.autosave-interval-seconds", 120));
        long ticks = intervalSec * 20L;
        autosaveTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(this, () -> playerDataManager.saveAllDirtyAsync(), ticks, ticks);
    }

    @Override
    public void onDisable() {
        if (autosaveTaskId != -1) {
            Bukkit.getScheduler().cancelTask(autosaveTaskId);
            autosaveTaskId = -1;
        }
        if (eventManager != null) {
            eventManager.stopAutoScheduler();
            eventManager.endEvent(false);
        }
        if (abilityManager != null) {
            abilityManager.stopTasks();
        }
        if (energyManager != null) {
            energyManager.stopTasks();
        }
        if (playerDataManager != null) {
            playerDataManager.shutdown();
        }
        getLogger().info("AetherSMP wurde sauber heruntergefahren.");
    }
}
