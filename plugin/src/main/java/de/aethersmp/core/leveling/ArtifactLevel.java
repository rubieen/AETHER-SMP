package de.aethersmp.core.leveling;

/**
 * Die fünf offiziellen Entwicklungsstufen eines Artefakts.
 */
public enum ArtifactLevel {
    ERWACHT(1, "ERWACHT"),
    ERFAHREN(2, "ERFAHREN"),
    VERSTAERKT(3, "VERSTÄRKT"),
    ERWECKT(4, "ERWECKT"),
    MEISTER(5, "MEISTER");

    private final int level;
    private final String defaultTitle;

    ArtifactLevel(int level, String defaultTitle) {
        this.level = level;
        this.defaultTitle = defaultTitle;
    }

    public int getLevel() {
        return level;
    }

    public String getDefaultTitle() {
        return defaultTitle;
    }

    public static ArtifactLevel fromInt(int level) {
        int clamped = Math.max(1, Math.min(5, level));
        for (ArtifactLevel value : values()) {
            if (value.level == clamped) {
                return value;
            }
        }
        return ERWACHT;
    }
}
