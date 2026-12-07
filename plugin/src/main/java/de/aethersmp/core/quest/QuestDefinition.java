package de.aethersmp.core.quest;

import de.aethersmp.core.item.AetherItemType;

import java.util.Map;
import java.util.Set;

/**
 * Konfigurierte Quest-Definition aus quests.yml.
 */
public record QuestDefinition(
        String id,
        String name,
        String description,
        QuestType type,
        int targetAmount,
        Set<String> targetKeys,
        int rewardXp,
        double rewardEnergy,
        Map<AetherItemType, Integer> rewardItems
) {
}
