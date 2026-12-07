package de.aethersmp.core.artifact;

import java.util.Optional;

/**
 * Die sechs eigenständigen Aether-Artefakte.
 */
public enum ArtifactType {
    INFERNO("inferno_artifact"),
    TIDAL("tidal_artifact"),
    VERDANT("verdant_artifact"),
    VOLT("volt_artifact"),
    UMBRA("umbra_artifact"),
    SOLIS("solis_artifact");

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
