package de.aethersmp.core.item;

import de.aethersmp.core.AetherSMP;
import de.aethersmp.core.artifact.ArtifactType;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;

import java.util.List;
import java.util.Optional;

/**
 * Zentrale Zuordnung zwischen Plugin-Item-IDs, Resourcepack-Modellen (item_model)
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
            List.of("Ein kristalliner Splitter reiner Aether-Energie.", "Wird zum Aufwerten von Gems benötigt.")
    ),
    ANCIENT_RUNE(
            "ancient_rune",
            "Uralte Rune",
            Material.FLINT,
            ItemRarity.RARE,
            64,
            false,
            List.of("Eine gemeißelte Steintafel mit leuchtendem Siegel.", "Schaltet höhere Gem-Stufen frei.")
    ),
    ENERGY_CORE(
            "energy_core",
            "Energiekern",
            Material.AMETHYST_SHARD,
            ItemRarity.RARE,
            16,
            false,
            List.of("Enthält verdichtetes Aether-Plasma.", "Rechtsklick stellt Gem-Energie wieder her.")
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

    // Die sieben Haupt-Gems
    DASH_GEM(
            "dash_gem",
            "Dash-Gem",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundener Wind-Gem.", "Passiv: Doppelsprung | Rechtsklick: Wind-Dash")
    ),
    INFERNO_GEM(
            "inferno_gem",
            "Inferno-Gem",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundener Feuer-Gem.", "Rechtsklick: Aktiv 1 | Shift+Rechtsklick: Ultimate")
    ),
    TIDAL_GEM(
            "tidal_gem",
            "Tidal-Gem",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundener Wasser-Gem.", "Rechtsklick: Aktiv 1 | Shift+Rechtsklick: Ultimate")
    ),
    VERDANT_GEM(
            "verdant_gem",
            "Verdant-Gem",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundener Natur-Gem.", "Rechtsklick: Aktiv 1 | Shift+Rechtsklick: Ultimate")
    ),
    VOLT_GEM(
            "volt_gem",
            "Volt-Gem",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundener Blitz-Gem.", "Rechtsklick: Aktiv 1 | Shift+Rechtsklick: Ultimate")
    ),
    UMBRA_GEM(
            "umbra_gem",
            "Umbra-Gem",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundener Schatten-Gem.", "Rechtsklick: Aktiv 1 | Shift+Rechtsklick: Ultimate")
    ),
    SOLIS_GEM(
            "solis_gem",
            "Solis-Gem",
            Material.PAPER,
            ItemRarity.ARTIFACT,
            1,
            true,
            List.of("Gebundener Licht-Gem.", "Rechtsklick: Aktiv 1 | Shift+Rechtsklick: Ultimate")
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
            case DASH -> DASH_GEM;
            case INFERNO -> INFERNO_GEM;
            case TIDAL -> TIDAL_GEM;
            case VERDANT -> VERDANT_GEM;
            case VOLT -> VOLT_GEM;
            case UMBRA -> UMBRA_GEM;
            case SOLIS -> SOLIS_GEM;
        };
    }

    public Optional<ArtifactType> toArtifactType() {
        return switch (this) {
            case DASH_GEM -> Optional.of(ArtifactType.DASH);
            case INFERNO_GEM -> Optional.of(ArtifactType.INFERNO);
            case TIDAL_GEM -> Optional.of(ArtifactType.TIDAL);
            case VERDANT_GEM -> Optional.of(ArtifactType.VERDANT);
            case VOLT_GEM -> Optional.of(ArtifactType.VOLT);
            case UMBRA_GEM -> Optional.of(ArtifactType.UMBRA);
            case SOLIS_GEM -> Optional.of(ArtifactType.SOLIS);
            default -> Optional.empty();
        };
    }
}
