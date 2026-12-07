package de.aethersmp.core.playerdata;

import de.aethersmp.core.artifact.ArtifactType;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Persistentes Spielerprofil mit UUID, Artefakt-Fortschritt, Energie,
 * Cooldowns (relog-sicher) und Quest-Daten.
 */
public final class PlayerProfile {

    private final UUID uuid;
    private String lastKnownName;
    private ArtifactType artifact;
    private int level;
    private int artifactXp;
    private double energy;
    private long lastSwitchTimestamp;
    private boolean bossBarEnabled;

    private final Map<String, Long> abilityCooldownUntil = new HashMap<>();
    private final Map<String, Integer> questProgress = new HashMap<>();
    private final Set<String> completedQuests = new HashSet<>();
    private final Set<String> discoveredBiomes = new HashSet<>();

    private boolean dirty;

    public PlayerProfile(UUID uuid, String lastKnownName, double startingEnergy, boolean bossBarEnabled) {
        this.uuid = uuid;
        this.lastKnownName = lastKnownName != null ? lastKnownName : "Unknown";
        this.artifact = null;
        this.level = 1;
        this.artifactXp = 0;
        this.energy = startingEnergy;
        this.lastSwitchTimestamp = 0L;
        this.bossBarEnabled = bossBarEnabled;
        this.dirty = true;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getLastKnownName() {
        return lastKnownName;
    }

    public void setLastKnownName(String lastKnownName) {
        if (lastKnownName != null && !lastKnownName.equals(this.lastKnownName)) {
            this.lastKnownName = lastKnownName;
            this.dirty = true;
        }
    }

    public ArtifactType getArtifact() {
        return artifact;
    }

    public boolean hasArtifact() {
        return artifact != null;
    }

    public void setArtifact(ArtifactType artifact) {
        this.artifact = artifact;
        this.dirty = true;
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = Math.max(1, Math.min(5, level));
        this.dirty = true;
    }

    public int getArtifactXp() {
        return artifactXp;
    }

    public void setArtifactXp(int artifactXp) {
        this.artifactXp = Math.max(0, artifactXp);
        this.dirty = true;
    }

    public void addArtifactXp(int delta) {
        if (delta > 0) {
            this.artifactXp = Math.max(0, this.artifactXp + delta);
            this.dirty = true;
        }
    }

    public double getEnergy() {
        return energy;
    }

    public void setEnergy(double energy, double maxEnergy) {
        double clamped = Math.max(0.0, Math.min(maxEnergy, energy));
        if (Math.abs(clamped - this.energy) > 1e-6) {
            this.energy = clamped;
            this.dirty = true;
        }
    }

    public long getLastSwitchTimestamp() {
        return lastSwitchTimestamp;
    }

    public void setLastSwitchTimestamp(long lastSwitchTimestamp) {
        this.lastSwitchTimestamp = lastSwitchTimestamp;
        this.dirty = true;
    }

    public boolean isBossBarEnabled() {
        return bossBarEnabled;
    }

    public void setBossBarEnabled(boolean bossBarEnabled) {
        this.bossBarEnabled = bossBarEnabled;
        this.dirty = true;
    }

    public long getCooldownUntil(String abilityKey) {
        return abilityCooldownUntil.getOrDefault(abilityKey, 0L);
    }

    public void setCooldownUntil(String abilityKey, long epochMillis) {
        abilityCooldownUntil.put(abilityKey, epochMillis);
        this.dirty = true;
    }

    public Map<String, Long> getAllCooldowns() {
        return Collections.unmodifiableMap(abilityCooldownUntil);
    }

    public void putCooldownRaw(String abilityKey, long epochMillis) {
        abilityCooldownUntil.put(abilityKey, epochMillis);
    }

    public int getQuestProgress(String questId) {
        return questProgress.getOrDefault(questId, 0);
    }

    public void setQuestProgress(String questId, int progress) {
        questProgress.put(questId, Math.max(0, progress));
        this.dirty = true;
    }

    public Map<String, Integer> getAllQuestProgress() {
        return Collections.unmodifiableMap(questProgress);
    }

    public void putQuestProgressRaw(String questId, int progress) {
        questProgress.put(questId, Math.max(0, progress));
    }

    public boolean isQuestCompleted(String questId) {
        return completedQuests.contains(questId);
    }

    public void markQuestCompleted(String questId) {
        if (completedQuests.add(questId)) {
            this.dirty = true;
        }
    }

    public void resetQuest(String questId) {
        completedQuests.remove(questId);
        questProgress.remove(questId);
        this.dirty = true;
    }

    public Set<String> getCompletedQuests() {
        return Collections.unmodifiableSet(completedQuests);
    }

    public void addCompletedQuestRaw(String questId) {
        completedQuests.add(questId);
    }

    public boolean hasDiscoveredBiome(String biomeKey) {
        return discoveredBiomes.contains(biomeKey);
    }

    public boolean markBiomeDiscovered(String biomeKey) {
        boolean added = discoveredBiomes.add(biomeKey);
        if (added) {
            this.dirty = true;
        }
        return added;
    }

    public Set<String> getDiscoveredBiomes() {
        return Collections.unmodifiableSet(discoveredBiomes);
    }

    public void addDiscoveredBiomeRaw(String biomeKey) {
        discoveredBiomes.add(biomeKey);
    }

    public void resetArtifactData(double startingEnergy) {
        this.artifact = null;
        this.level = 1;
        this.artifactXp = 0;
        this.energy = startingEnergy;
        this.abilityCooldownUntil.clear();
        this.dirty = true;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void setDirty(boolean dirty) {
        this.dirty = dirty;
    }
}
