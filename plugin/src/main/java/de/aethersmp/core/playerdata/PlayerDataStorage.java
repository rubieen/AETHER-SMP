package de.aethersmp.core.playerdata;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Abstraktion für persistente Spielerdaten (SQLite oder YAML).
 */
public interface PlayerDataStorage {

    record EnergyLeaderboardEntry(UUID uuid, String playerName, double energy, int level) {
    }

    void init() throws Exception;

    Optional<PlayerProfile> load(UUID uuid) throws Exception;

    void save(PlayerProfile profile) throws Exception;

    List<EnergyLeaderboardEntry> getTopEnergy(int limit) throws Exception;

    void close();
}
