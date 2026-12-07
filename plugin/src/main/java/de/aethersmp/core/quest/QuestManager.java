package de.aethersmp.core.quest;

import de.aethersmp.core.AetherSMP;
import de.aethersmp.core.config.ConfigManager;
import de.aethersmp.core.energy.EnergyManager;
import de.aethersmp.core.item.AetherItemType;
import de.aethersmp.core.item.ItemManager;
import de.aethersmp.core.leveling.LevelingManager;
import de.aethersmp.core.playerdata.PlayerDataManager;
import de.aethersmp.core.playerdata.PlayerProfile;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Verwaltet Quest-Definitionen, Fortschritt pro Spieler und Belohnungen.
 */
public final class QuestManager {

    private final AetherSMP plugin;
    private final ConfigManager configManager;
    private final PlayerDataManager playerDataManager;
    private final EnergyManager energyManager;
    private final LevelingManager levelingManager;
    private final ItemManager itemManager;

    private final Map<String, QuestDefinition> quests = new LinkedHashMap<>();

    public QuestManager(
            AetherSMP plugin,
            ConfigManager configManager,
            PlayerDataManager playerDataManager,
            EnergyManager energyManager,
            LevelingManager levelingManager,
            ItemManager itemManager
    ) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.playerDataManager = playerDataManager;
        this.energyManager = energyManager;
        this.levelingManager = levelingManager;
        this.itemManager = itemManager;
    }

    public void loadQuests() {
        quests.clear();
        ConfigurationSection sec = configManager.getQuestsConfig().getConfigurationSection("quests");
        if (sec == null) {
            return;
        }
        for (String id : sec.getKeys(false)) {
            ConfigurationSection qSec = sec.getConfigurationSection(id);
            if (qSec == null) {
                continue;
            }
            Optional<QuestType> typeOpt = QuestType.fromString(qSec.getString("type", "KILL_MOBS"));
            if (typeOpt.isEmpty()) {
                continue;
            }
            String name = qSec.getString("name", id);
            String desc = qSec.getString("description", "");
            int targetAmount = Math.max(1, qSec.getInt("target-amount", 1));
            String rawKeys = qSec.getString("target-key", "ANY_HOSTILE");
            Set<String> targetKeys = new HashSet<>();
            for (String token : rawKeys.split(",")) {
                String trimmed = token.trim().toUpperCase();
                if (!trimmed.isEmpty()) {
                    targetKeys.add(trimmed);
                }
            }
            int rewardXp = Math.max(0, qSec.getInt("rewards.xp", 50));
            double rewardEnergy = Math.max(0.0, qSec.getDouble("rewards.energy", 15.0));
            Map<AetherItemType, Integer> rewardItems = new EnumMap<>(AetherItemType.class);
            ConfigurationSection itemsSec = qSec.getConfigurationSection("rewards.items");
            if (itemsSec != null) {
                for (String itemKey : itemsSec.getKeys(false)) {
                    Optional<AetherItemType> itemOpt = AetherItemType.fromId(itemKey);
                    int amt = itemsSec.getInt(itemKey, 0);
                    if (itemOpt.isPresent() && amt > 0) {
                        rewardItems.put(itemOpt.get(), amt);
                    }
                }
            }
            quests.put(id, new QuestDefinition(id, name, desc, typeOpt.get(), targetAmount, targetKeys, rewardXp, rewardEnergy, rewardItems));
        }
    }

    public Collection<QuestDefinition> getAllQuests() {
        return quests.values();
    }

    public void handleMobKill(Player player, EntityType entityType, boolean isHostile) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        for (QuestDefinition quest : quests.values()) {
            if (profile.isQuestCompleted(quest.id())) {
                continue;
            }
            if (quest.type() != QuestType.KILL_MOBS && quest.type() != QuestType.DAILY_TASK) {
                continue;
            }
            boolean matches = (quest.targetKeys().contains("ANY_HOSTILE") && isHostile)
                    || quest.targetKeys().contains(entityType.name());
            if (matches) {
                incrementProgress(player, profile, quest, 1);
            }
        }
    }

    public void handleMaterialCollect(Player player, Material material, int amount) {
        if (amount <= 0) {
            return;
        }
        PlayerProfile profile = playerDataManager.getProfile(player);
        for (QuestDefinition quest : quests.values()) {
            if (profile.isQuestCompleted(quest.id()) || quest.type() != QuestType.COLLECT_MATERIALS) {
                continue;
            }
            if (quest.targetKeys().contains(material.name()) || quest.targetKeys().contains("ANY")) {
                incrementProgress(player, profile, quest, amount);
            }
        }
    }

    public void handleBiomeDiscovery(Player player, String biomeKey) {
        PlayerProfile profile = playerDataManager.getProfile(player);
        for (QuestDefinition quest : quests.values()) {
            if (profile.isQuestCompleted(quest.id()) || quest.type() != QuestType.EXPLORE_BIOMES) {
                continue;
            }
            if (quest.targetKeys().contains("ANY_BIOME") || quest.targetKeys().contains(biomeKey.toUpperCase())) {
                incrementProgress(player, profile, quest, 1);
            }
        }
    }

    private void incrementProgress(Player player, PlayerProfile profile, QuestDefinition quest, int delta) {
        int next = Math.min(quest.targetAmount(), profile.getQuestProgress(quest.id()) + delta);
        profile.setQuestProgress(quest.id(), next);
        if (next >= quest.targetAmount()) {
            profile.markQuestCompleted(quest.id());
            levelingManager.addArtifactXp(player, quest.rewardXp());
            energyManager.addEnergy(player, quest.rewardEnergy());
            for (Map.Entry<AetherItemType, Integer> entry : quest.rewardItems().entrySet()) {
                ItemStack reward = itemManager.createMaterialItem(entry.getKey(), entry.getValue());
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(reward);
                for (ItemStack drop : overflow.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), drop);
                }
            }
            configManager.send(player, "quest.completed", Map.of("quest", quest.name()));
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.3f);
        }
    }

    public static boolean isHostileEntity(org.bukkit.entity.Entity entity) {
        return entity instanceof Monster;
    }
}
