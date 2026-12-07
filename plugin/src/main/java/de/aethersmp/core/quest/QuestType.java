package de.aethersmp.core.quest;

import java.util.Optional;

/**
 * Unterstützte Quest-Typen im AetherSMP.
 */
public enum QuestType {
    KILL_MOBS,
    COLLECT_MATERIALS,
    EXPLORE_BIOMES,
    DAILY_TASK;

    public static Optional<QuestType> fromString(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(QuestType.valueOf(value.trim().toUpperCase()));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
