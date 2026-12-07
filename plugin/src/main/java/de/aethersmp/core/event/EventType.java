package de.aethersmp.core.event;

import java.util.Optional;

/**
 * Die fünf modularen Aether-Server-Events.
 */
public enum EventType {
    AETHER_INVASION("Aether-Invasion", "Aether-Kreaturen fallen in ein Zielgebiet ein."),
    CRYSTAL_RUSH("Crystal Rush", "Sichere den Aether-Kristall im Zielbereich."),
    ANCIENT_TEMPLE("Ancient Temple", "Bezwinge die Tempelwächter bevor sich die Kammer schließt."),
    AETHER_BOSS("Aether Boss", "Ein mächtiger Aether-Wächter wurde beschworen!"),
    ARTIFACT_TOURNAMENT("Artifact Tournament", "Beweise die Macht deines Artefakts im Turnier!");

    private final String displayName;
    private final String description;

    EventType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public static Optional<EventType> fromString(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(EventType.valueOf(value.trim().toUpperCase()));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
