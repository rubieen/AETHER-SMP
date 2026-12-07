package de.aethersmp.core.artifact;

import java.util.Optional;

/**
 * Die sieben eigenständigen Aether-Gems.
 */
public enum ArtifactType {
    DASH("dash_gem"),
    INFERNO("inferno_gem"),
    TIDAL("tidal_gem"),
    VERDANT("verdant_gem"),
    VOLT("volt_gem"),
    UMBRA("umbra_gem"),
    SOLIS("solis_gem");

    private final String defaultModelId;

    ArtifactType(String defaultModelId) {
        this.defaultModelId = defaultModelId;
    }

    public String getDefaultModelId() {
        return defaultModelId;
    }

    public static Optional<ArtifactType> fromString(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(ArtifactType.valueOf(value.trim().toUpperCase()));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
