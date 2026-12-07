package de.aethersmp.core.gui;

import de.aethersmp.core.ability.AbilityManager;
import de.aethersmp.core.ability.AbilitySlot;
import de.aethersmp.core.artifact.ArtifactDefinition;
import de.aethersmp.core.artifact.ArtifactManager;
import de.aethersmp.core.artifact.ArtifactType;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.energy.EnergyManager;
import de.aethersmp.core.item.AetherItemType;
import de.aethersmp.core.item.ItemManager;
import de.aethersmp.core.leveling.LevelRequirement;
import de.aethersmp.core.leveling.LevelingManager;
import de.aethersmp.core.playerdata.PlayerDataManager;
import de.aethersmp.core.playerdata.PlayerProfile;
import de.aethersmp.core.quest.QuestDefinition;
import de.aethersmp.core.quest.QuestManager;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Erstellt und steuert das einheitliche AetherSMP-Gem-GUI-System.
 */
public final class GuiManager {

    private final ConfigManager configManager;
    private final PlayerDataManager playerDataManager;
    private final ArtifactManager artifactManager;
    private final EnergyManager energyManager;
    private final LevelingManager levelingManager;
    private final AbilityManager abilityManager;
    private final QuestManager questManager;
    private final ItemManager itemManager;

    public GuiManager(
            ConfigManager configManager,
            PlayerDataManager playerDataManager,
            ArtifactManager artifactManager,
            EnergyManager energyManager,
            LevelingManager levelingManager,
            AbilityManager abilityManager,
            QuestManager questManager,
            ItemManager itemManager
    ) {
        this.configManager = configManager;
        this.playerDataManager = playerDataManager;
        this.artifactManager = artifactManager;
        this.energyManager = energyManager;
        this.levelingManager = levelingManager;
        this.abilityManager = abilityManager;
        this.questManager = questManager;
        this.itemManager = itemManager;
    }

    public void openMainMenu(Player player) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (!profile.hasArtifact()) {
            if (artifactManager.getSelectionMode() == ArtifactManager.SelectionMode.RANDOM_ON_FIRST_JOIN) {
                artifactManager.assignRandomArtifact(player);
            } else {
                openSelectionMenu(player);
                return;
            }
        }

        ArtifactDefinition def = artifactManager.getDefinition(profile.getArtifact());
        LevelRequirement curReq = levelingManager.getRequirement(profile.getLevel());
        AetherMenuHolder holder = new AetherMenuHolder(AetherMenuType.MAIN);
        Inventory inv = Bukkit.createInventory(holder, 36,
                configManager.parse("<gradient:#63E6FF:#D9C589><bold>AETHER GEM</bold></gradient>"));
        holder.setInventory(inv);
        fillBorder(inv);

        // Gem-Übersicht (Slot 13)
        List<String> artLore = new ArrayList<>();
        artLore.add("<dark_gray>Element: <white>" + def.element());
        artLore.add("<gray>Stufe: <gold>" + profile.getLevel() + " – " + curReq.title());
        artLore.add("");
        for (String line : def.description()) {
            artLore.add("<gray>" + line);
        }
        inv.setItem(13, itemManager.createGuiIcon(
                def.modelId(),
                "<gradient:" + def.primaryColor() + ":" + def.secondaryColor() + "><bold>" + def.displayName() + "</bold></gradient>",
                artLore,
                "noop"
        ));

        // Energie = Level-Fortschritt (Slot 11)
        double energy = profile.getEnergy();
        double maxOrNext = profile.getLevel() < 5
                ? levelingManager.getRequirement(profile.getLevel() + 1).requiredXp()
                : energyManager.getMaxEnergy();
        String energyBar = EnergyManager.buildProgressBar(energy, maxOrNext, 10, "<aqua>■", "<dark_gray>■");
        inv.setItem(11, itemManager.createGuiIcon(
                "icon_energy",
                "<aqua><bold>Gem-Energie (Level)</bold>",
                List.of(
                        "<gray>Gesammelt: <aqua>" + String.format("%.0f", energy) + "<dark_gray>/<white>" + String.format("%.0f", maxOrNext),
                        energyBar,
                        "<dark_gray>Fähigkeiten kosten keine Energie!",
                        "<dark_gray>Klicke zum Umschalten der Bossbar"
                ),
                "toggle_bossbar"
        ));

        // Level-Status (Slot 15)
        List<String> lvlLore = new ArrayList<>();
        lvlLore.add("<gray>Aktuelle Stufe: <gold>" + profile.getLevel() + " (" + curReq.title() + ")");
        if (profile.getLevel() < 5) {
            LevelRequirement nextReq = levelingManager.getRequirement(profile.getLevel() + 1);
            lvlLore.add("<gray>Nächste Stufe: <white>" + nextReq.requiredXp() + " Energie");
            lvlLore.add("<gray>" + nextReq.summary());
        } else {
            lvlLore.add("<green>Maximale Gem-Stufe erreicht!");
        }
        inv.setItem(15, itemManager.createGuiIcon("icon_xp", "<gold><bold>Gem-Entwicklung</bold>", lvlLore, "noop"));

        // Navigation Buttons
        inv.setItem(20, itemManager.createGuiIcon(
                "icon_abilities",
                "<aqua><bold>Fähigkeiten</bold>",
                List.of("<gray>Passiv, Aktiv & Ultimate ansehen", "<gray>(Nur Abklingzeit, 0 Energie)."),
                "open_abilities"
        ));
        inv.setItem(22, itemManager.createGuiIcon(
                "icon_upgrade",
                "<gold><bold>Verbesserung</bold>",
                List.of("<gray>Gem mit Energie & Materialien", "<gray>auf die nächste Stufe heben."),
                "open_upgrade"
        ));
        inv.setItem(24, itemManager.createGuiIcon(
                "icon_quests",
                "<green><bold>Quests</bold>",
                List.of("<gray>Aufgaben für Gem-Energie", "<gray>und Splitter abschließen."),
                "open_quests"
        ));
        inv.setItem(31, itemManager.createGuiIcon(
                "icon_info",
                "<yellow><bold>Informationen</bold>",
                List.of("<gray>Steuerung & Hinweise zum", "<gray>Aether-Gem-System."),
                "open_info"
        ));
        inv.setItem(35, itemManager.createGuiIcon("icon_close", "<red><bold>Schließen</bold>", List.of("<gray>Menü schließen"), "close"));

        player.openInventory(inv);
    }

    public void openSelectionMenu(Player player) {
        AetherMenuHolder holder = new AetherMenuHolder(AetherMenuType.SELECT);
        Inventory inv = Bukkit.createInventory(holder, 27,
                configManager.parse("<gradient:#63E6FF:#D9C589><bold>GEM WÄHLEN</bold></gradient>"));
        holder.setInventory(inv);
        fillBorder(inv);

        int[] slots = {10, 11, 12, 13, 14, 15, 16};
        ArtifactType[] types = ArtifactType.values();
        for (int i = 0; i < types.length && i < slots.length; i++) {
            ArtifactDefinition def = artifactManager.getDefinition(types[i]);
            List<String> lore = new ArrayList<>();
            lore.add("<dark_gray>Element: <white>" + def.element());
            lore.add("");
            for (String line : def.description()) {
                lore.add("<gray>" + line);
            }
            lore.add("");
            lore.add("<green>Klicken zum Auswählen");
            inv.setItem(slots[i], itemManager.createGuiIcon(
                    def.modelId(),
                    "<gradient:" + def.primaryColor() + ":" + def.secondaryColor() + "><bold>" + def.displayName() + "</bold></gradient>",
                    lore,
                    "select_" + types[i].name()
            ));
        }

        inv.setItem(26, itemManager.createGuiIcon("icon_close", "<red><bold>Schließen</bold>", List.of(), "close"));
        player.openInventory(inv);
    }

    public void openAbilitiesMenu(Player player) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (!profile.hasArtifact()) {
            openMainMenu(player);
            return;
        }
        ArtifactType type = profile.getArtifact();
        AetherMenuHolder holder = new AetherMenuHolder(AetherMenuType.ABILITIES);
        Inventory inv = Bukkit.createInventory(holder, 27,
                configManager.parse("<gradient:#63E6FF:#8E5BFF><bold>GEM-FÄHIGKEITEN</bold></gradient>"));
        holder.setInventory(inv);
        fillBorder(inv);

        placeAbilitySlot(inv, 11, profile, type, AbilitySlot.PASSIVE);
        placeAbilitySlot(inv, 13, profile, type, AbilitySlot.ACTIVE_1);
        placeAbilitySlot(inv, 15, profile, type, AbilitySlot.ULTIMATE);

        inv.setItem(18, itemManager.createGuiIcon("icon_back", "<yellow><bold>Zurück</bold>", List.of("<gray>Zum Hauptmenü"), "open_main"));
        inv.setItem(26, itemManager.createGuiIcon("icon_close", "<red><bold>Schließen</bold>", List.of(), "close"));
        player.openInventory(inv);
    }

    private void placeAbilitySlot(Inventory inv, int slotIndex, PlayerProfile profile, ArtifactType type, AbilitySlot abilitySlot) {
        ConfigurationSection sec = abilityManager.getAbilitySection(type, abilitySlot);
        boolean unlocked = profile.getLevel() >= abilitySlot.getUnlockLevel();
        String name = sec != null ? sec.getString("name", abilitySlot.getLabel()) : abilitySlot.getLabel();
        String desc = sec != null ? sec.getString("description", "") : "";

        List<String> lore = new ArrayList<>();
        lore.add("<dark_gray>Typ: <white>" + abilitySlot.getLabel());
        lore.add(unlocked
                ? "<green>Status: Freigeschaltet"
                : "<red>Status: Gesperrt (Stufe " + abilitySlot.getUnlockLevel() + ")");
        if (abilitySlot != AbilitySlot.PASSIVE && sec != null) {
            double effectiveCd = abilityManager.getEffectiveCooldownSeconds(profile, sec, abilitySlot);
            lore.add("<yellow>Abklingzeit: <white>" + String.format("%.1f", effectiveCd) + "s");
            lore.add("<aqua>Energiekosten: <green>Keine (Nur Cooldown)");
        }
        lore.add("");
        lore.add("<gray>" + desc);

        String icon = unlocked ? "icon_unlocked" : "icon_locked";
        String action = (unlocked && abilitySlot != AbilitySlot.PASSIVE) ? "cast_" + abilitySlot.name() : "noop";
        if (unlocked && abilitySlot != AbilitySlot.PASSIVE) {
            lore.add("");
            lore.add("<aqua>Klicke hier oder nutze dein Gem-Item!");
        }
        inv.setItem(slotIndex, itemManager.createGuiIcon(
                icon,
                (unlocked ? "<gold>" : "<red>") + "<bold>" + name + "</bold>",
                lore,
                action
        ));
    }

    public void openUpgradeMenu(Player player) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        if (!profile.hasArtifact()) {
            openMainMenu(player);
            return;
        }
        AetherMenuHolder holder = new AetherMenuHolder(AetherMenuType.UPGRADE);
        Inventory inv = Bukkit.createInventory(holder, 27,
                configManager.parse("<gradient:#F5B841:#63E6FF><bold>GEM VERBESSERN</bold></gradient>"));
        holder.setInventory(inv);
        fillBorder(inv);

        int currentLevel = profile.getLevel();
        LevelRequirement curReq = levelingManager.getRequirement(currentLevel);
        inv.setItem(11, itemManager.createGuiIcon(
                artifactManager.getDefinition(profile.getArtifact()).modelId(),
                "<gold><bold>Aktuelle Stufe: " + currentLevel + " (" + curReq.title() + ")</bold>",
                List.of("<gray>" + curReq.summary(), "", "<gray>Gem-Energie: <aqua>" + String.format("%.0f", profile.getEnergy())),
                "noop"
        ));

        if (currentLevel >= 5) {
            inv.setItem(15, itemManager.createGuiIcon(
                    "icon_unlocked",
                    "<green><bold>Meisterstufe erreicht</bold>",
                    List.of("<gray>Dein Gem ist vollständig entwickelt!"),
                    "noop"
            ));
        } else {
            LevelRequirement nextReq = levelingManager.getRequirement(currentLevel + 1);
            boolean hasEnergy = profile.getEnergy() + 1e-6 >= nextReq.requiredXp();
            boolean hasMats = itemManager.hasMaterials(player, nextReq.requiredMaterials());

            List<String> lore = new ArrayList<>();
            lore.add("<gray>Ziel: <gold>Stufe " + nextReq.level() + " – " + nextReq.title());
            lore.add("<gray>" + nextReq.summary());
            lore.add("");
            lore.add((hasEnergy ? "<green>✔ " : "<red>✘ ") + "Gem-Energie: <white>"
                    + String.format("%.0f", profile.getEnergy()) + " / " + nextReq.requiredXp());
            for (Map.Entry<AetherItemType, Integer> e : nextReq.requiredMaterials().entrySet()) {
                int owned = itemManager.countMaterial(player, e.getKey());
                boolean ok = owned >= e.getValue();
                lore.add((ok ? "<green>✔ " : "<red>✘ ") + e.getKey().getDisplayName() + ": <white>" + owned + " / " + e.getValue());
            }
            lore.add("");
            lore.add(hasEnergy && hasMats ? "<green><bold>Klicken zum Verbessern!" : "<red>Anforderungen noch nicht erfüllt");

            inv.setItem(15, itemManager.createGuiIcon(
                    "icon_upgrade",
                    "<gold><bold>Auf Stufe " + nextReq.level() + " aufwerten</bold>",
                    lore,
                    "perform_upgrade"
            ));
        }

        inv.setItem(18, itemManager.createGuiIcon("icon_back", "<yellow><bold>Zurück</bold>", List.of("<gray>Zum Hauptmenü"), "open_main"));
        inv.setItem(26, itemManager.createGuiIcon("icon_close", "<red><bold>Schließen</bold>", List.of(), "close"));
        player.openInventory(inv);
    }

    public void openQuestsMenu(Player player) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        AetherMenuHolder holder = new AetherMenuHolder(AetherMenuType.QUESTS);
        Inventory inv = Bukkit.createInventory(holder, 27,
                configManager.parse("<gradient:#38B86D:#F5D042><bold>AETHER QUESTS</bold></gradient>"));
        holder.setInventory(inv);
        fillBorder(inv);

        int[] slots = {10, 11, 12, 13, 14, 15, 16};
        int idx = 0;
        for (QuestDefinition q : questManager.getAllQuests()) {
            if (idx >= slots.length) {
                break;
            }
            boolean done = profile.isQuestCompleted(q.id());
            int prog = profile.getQuestProgress(q.id());
            List<String> lore = new ArrayList<>();
            lore.add("<gray>" + q.description());
            lore.add("");
            lore.add(done
                    ? "<green>Status: Abgeschlossen"
                    : "<aqua>Fortschritt: <white>" + prog + " / " + q.targetAmount());
            lore.add("<gold>Belohnung: <aqua>" + String.format("%.0f", q.rewardEnergy()) + " Energie");
            inv.setItem(slots[idx++], itemManager.createGuiIcon(
                    done ? "icon_unlocked" : "icon_quests",
                    (done ? "<green>" : "<yellow>") + "<bold>" + q.name() + "</bold>",
                    lore,
                    "noop"
            ));
        }

        inv.setItem(18, itemManager.createGuiIcon("icon_back", "<yellow><bold>Zurück</bold>", List.of("<gray>Zum Hauptmenü"), "open_main"));
        inv.setItem(26, itemManager.createGuiIcon("icon_close", "<red><bold>Schließen</bold>", List.of(), "close"));
        player.openInventory(inv);
    }

    public void openInfoMenu(Player player) {
        AetherMenuHolder holder = new AetherMenuHolder(AetherMenuType.INFO);
        Inventory inv = Bukkit.createInventory(holder, 27,
                configManager.parse("<gradient:#63E6FF:#D9C589><bold>AETHER GEM-HANDBUCH</bold></gradient>"));
        holder.setInventory(inv);
        fillBorder(inv);

        inv.setItem(11, itemManager.createGuiIcon(
                "icon_abilities",
                "<aqua><bold>Fähigkeiten auslösen</bold>",
                List.of(
                        "<gray>Halte deinen Gem in Offhand oder Haupthand:",
                        "<aqua>Rechtsklick: <white>Aktiv 1 (ab Stufe 2)",
                        "<gold>Shift + Rechtsklick: <white>Ultimate (ab Stufe 5)",
                        "<gray>Dash-Gem Passiv: <white>2x Leertaste = Doppelsprung!"
                ),
                "noop"
        ));
        inv.setItem(13, itemManager.createGuiIcon(
                "icon_energy",
                "<aqua><bold>Energie = Level</bold>",
                List.of(
                        "<gray>Fähigkeiten kosten KEINE Energie,",
                        "<gray>sondern haben nur eine Abklingzeit!",
                        "<gray>Sammle Energie über Mobs, Quests,",
                        "<gray>Biome, Events & Energiekerne."
                ),
                "noop"
        ));
        inv.setItem(15, itemManager.createGuiIcon(
                "icon_xp",
                "<gold><bold>Gem-Entwicklung</bold>",
                List.of(
                        "<gray>Jeder Spieler startet mit einem zufälligen Gem.",
                        "<gray>Nutze <white>/gem upgrade<gray> für Stufen 1–5."
                ),
                "noop"
        ));

        inv.setItem(18, itemManager.createGuiIcon("icon_back", "<yellow><bold>Zurück</bold>", List.of("<gray>Zum Hauptmenü"), "open_main"));
        inv.setItem(26, itemManager.createGuiIcon("icon_close", "<red><bold>Schließen</bold>", List.of(), "close"));
        player.openInventory(inv);
    }

    public void handleAction(Player player, String actionTag) {
        if (actionTag == null || actionTag.equals("noop")) {
            return;
        }
        switch (actionTag) {
            case "close" -> player.closeInventory();
            case "open_main" -> openMainMenu(player);
            case "open_abilities" -> openAbilitiesMenu(player);
            case "open_upgrade" -> openUpgradeMenu(player);
            case "open_quests" -> openQuestsMenu(player);
            case "open_info" -> openInfoMenu(player);
            case "toggle_bossbar" -> {
                energyManager.toggleBossBar(player);
                openMainMenu(player);
            }
            case "perform_upgrade" -> {
                if (levelingManager.tryUpgrade(player)) {
                    openUpgradeMenu(player);
                }
            }
            case "cast_ACTIVE_1" -> {
                player.closeInventory();
                abilityManager.castAbility(player, AbilitySlot.ACTIVE_1);
            }
            case "cast_ULTIMATE" -> {
                player.closeInventory();
                abilityManager.castAbility(player, AbilitySlot.ULTIMATE);
            }
            default -> {
                if (actionTag.startsWith("select_")) {
                    String raw = actionTag.substring("select_".length());
                    ArtifactType.fromString(raw).ifPresent(type -> {
                        if (artifactManager.selectArtifact(player, type)) {
                            openMainMenu(player);
                        }
                    });
                }
            }
        }
    }

    private void fillBorder(Inventory inv) {
        ItemStack filler = itemManager.createGuiIcon("gui_filler", " ", List.of(), "noop");
        int size = inv.getSize();
        for (int i = 0; i < size; i++) {
            int row = i / 9;
            int col = i % 9;
            if (row == 0 || row == (size / 9 - 1) || col == 0 || col == 8) {
                inv.setItem(i, filler);
            }
        }
    }
}
