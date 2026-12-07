package de.aethersmp.core.item;

/**
 * Seltenheitsstufen für eigene Items und Gems.
 */
public enum ItemRarity {
    UNCOMMON("Ungewöhnlich", "#55FF88"),
    RARE("Selten", "#55CCFF"),
    EPIC("Episch", "#C778FF"),
    ARTIFACT("Gem", "#F5B841");

    private final String label;
    private final String hexColor;

    ItemRarity(String label, String hexColor) {
        this.label = label;
        this.hexColor = hexColor;
    }

    public String getLabel() {
        return label;
    }

    public String getHexColor() {
        return hexColor;
    }
}
