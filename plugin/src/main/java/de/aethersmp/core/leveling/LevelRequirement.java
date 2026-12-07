package de.aethersmp.core.leveling;

import de.aethersmp.core.item.AetherItemType;

import java.util.Map;

/**
 * Beschreibt Anforderungen und Zusammenfassung eines Artefakt-Levels.
 */
public record LevelRequirement(
        int level,
        String title,
        int requiredXp,
        Map<AetherItemType, Integer> requiredMaterials,
        String summary
) {
}
