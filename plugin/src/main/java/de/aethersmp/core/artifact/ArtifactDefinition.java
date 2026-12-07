package de.aethersmp.core.artifact;

import java.util.List;

/**
 * Konfigurierte Metadaten für eines der sechs Artefakte.
 */
public record ArtifactDefinition(
        ArtifactType type,
        String displayName,
        String element,
        String primaryColor,
        String secondaryColor,
        String modelId,
        List<String> description
) {
}
