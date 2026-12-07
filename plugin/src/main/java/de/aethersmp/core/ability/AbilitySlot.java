package de.aethersmp.core.ability;

/**
 * Die drei Hauptfähigkeits-Slots jedes Artefakts.
 */
public enum AbilitySlot {
    PASSIVE("passive", "Passiv", 1),
    ACTIVE_1("active1", "Aktiv 1", 2),
    ULTIMATE("ultimate", "Ultimate", 5);

    private final String configKey;
    private final String label;
    private final int unlockLevel;

    AbilitySlot(String configKey, String label, int unlockLevel) {
        this.configKey = configKey;
        this.label = label;
        this.unlockLevel = unlockLevel;
    }

    public String getConfigKey() {
        return configKey;
    }

    public String getLabel() {
        return label;
    }

    public int getUnlockLevel() {
        return unlockLevel;
    }
}
