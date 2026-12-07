package de.aethersmp.core.item;

import de.aethersmp.core.AetherSMP;
import de.aethersmp.core.artifact.ArtifactType;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;

import java.util.List;
import java.util.Optional;

/**
 * Zentrale Zuordnung zwischen Plugin-Item-IDs, Resourcepack-Modellen (1.21.4 item_model)
 * und Ingame-Metadaten.
 */
public enum AetherItemType {

    // Eigene Materialien
    AETHER_SHARD(
            "aether_shard",
            "Aether-Splitter",
            Material.AMETHYST_SHARD,
            ItemRarity.UNCOMMON,
            64,
            false,
            List.of("Ein kristalliner Splitter reiner Aether-Energie.", "Wird zum Aufwerten von Artefakten benötigt.")
    ),
    ANCIENT_RUNE(
            "ancient_rune",
            "Uralte Rune",
            Material.FLINT,
            ItemRarity.RARE,
            64,
            false,
            List.of("Eine gemeißelte Steintafel mit leuchtendem Siegel.", "Schaltet höhere Artefakt-Stufen frei.")
    ),
    ENERGY_CORE(
            "energy_core",
            "Energiekern",
            Material.AMETHYST_SHARD,
            ItemRarity.RARE,
            16,
            false,
            List.of("Enthält verdichtetes Aether-Plasma.", "Rechtsklick stellt Artefakt-Energie wieder her.")
    ),
    RELIC_FRAGMENT(
            "relic_fragment",
            "Reliktfragment",
            Material.FLINT,
            ItemRarity.EPIC,
            16,
            false,
            List.of("Bruchstück eines uralten Aether-Monolithen.", "Erforderlich für höchste Entwicklungsstufen.")
    ),

    // Die sechs Hauptartefakte
    INFERNO_ARTIFACT(
            "inferno_artifact",
            "Inferno-Artefakt",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundenes Feuer-Artefakt.", "Rechtsklick: Aktiv 1 | Shift+Rechtsklick: Ultimate")
    ),
    TIDAL_ARTIFACT(
            "tidal_artifact",
            "Tidal-Artefakt",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundenes Wasser-Artefakt.", "Rechtsklick: Aktiv 1 | Shift+Rechtsklick: Ultimate")
    ),
    VERDANT_ARTIFACT(
            "verdant_artifact",
            "Verdant-Artefakt",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundenes Natur-Artefakt.", "Rechtsklick: Aktiv 1 | Shift+Rechtsklick: Ultimate")
    ),
    VOLT_ARTIFACT(
            "volt_artifact",
            "Volt-Artefakt",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundenes Blitz-Artefakt.", "Rechtsklick: Aktiv 1 | Shift+Rechtsklick: Ultimate")
    ),
    UMBRA_ARTIFACT(
            "umbra_artifact",
            "Umbra-Artefakt",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundenes Schatten-Artefakt.", "Rechtsklick: Aktiv 1 | Shift+Rechtsklick: Ultimate")
    ),
    SOLIS_ARTIFACT(
            "solis_artifact",
            "Solis-Artefakt",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundenes Licht-Artefakt.", "Rechtsklick: Aktiv 1 | Shift+Rechtsklick: Ultimate")
    );

    private final String id;
    private final String displayName;
    private final Material baseMaterial;
    private final ItemRarity rarity;
    private final int maxStackSize;
    private final boolean artifactItem;
    private final List<String> defaultLore;

    AetherItemType(
            String id,
            String displayName,
            Material baseMaterial,
            ItemRarity rarity,
            int maxStackSize,
            boolean artifactItem,
            List<String> defaultLore
    ) {
        this.id = id;
        this.displayName = displayName;
        this.baseMaterial = baseMaterial;
        this.rarity = rarity;
        this.maxStackSize = maxStackSize;
        this.artifactItem = artifactItem;
        this.defaultLore = defaultLore;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Material getBaseMaterial() {
        return baseMaterial;
    }

    public ItemRarity getRarity() {
        return rarity;
    }

    public int getMaxStackSize() {
        return maxStackSize;
    }

    public boolean isArtifactItem() {
        return artifactItem;
    }

    public List<String> getDefaultLore() {
        return defaultLore;
    }

    public NamespacedKey getModelKey() {
        return new NamespacedKey(AetherSMP.RESOURCE_NAMESPACE, id);
    }

    public static Optional<AetherItemType> fromId(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        String normalized = id.trim().toLowerCase();
        for (AetherItemType type : values()) {
            if (type.id.equals(normalized) || type.name().equalsIgnoreCase(normalized)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }

    public static AetherItemType forArtifact(ArtifactType artifactType) {
        return switch (artifactType) {
            case INFERNO -> INFERNO_ARTIFACT;
            case TIDAL -> TIDAL_ARTIFACT;
            case VERDANT -> VERDANT_ARTIFACT;
            case VOLT -> VOLT_ARTIFACT;
            case UMBRA -> UMBRA_ARTIFACT;
            case SOLIS -> SOLIS_ARTIFACT;
        };
    }

    public Optional<ArtifactType> toArtifactType() {
        return switch (this) {
            case INFERNO_ARTIFACT -> Optional.of(ArtifactType.INFERNO);
            case TIDAL_ARTIFACT -> Optional.of(ArtifactType.TIDAL);
            case VERDANT_ARTIFACT -> Optional.of(ArtifactType.VERDANT);
            case VOLT_ARTIFACT -> Optional.of(ArtifactType.VOLT);
            case UMBRA_ARTIFACT -> Optional.of(ArtifactType.UMBRA);
            case SOLIS_ARTIFACT -> Optional.of(ArtifactType.SOLIS);
            default -> Optional.empty();
        };
    }
}
