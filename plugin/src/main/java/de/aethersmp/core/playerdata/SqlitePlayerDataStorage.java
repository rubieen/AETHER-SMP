package de.aethersmp.core.playerdata;

import de.aethersmp.core.artifact.ArtifactType;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * SQLite-Implementierung der Spielerdatenspeicherung.
 * Bietet transaktionale Sicherheit, schnelle Top-Abfragen und geringe Dateianzahl.
 */
public final class SqlitePlayerDataStorage implements PlayerDataStorage {

    private final File dbFile;
    private final double defaultStartingEnergy;
    private final boolean defaultBossBar;
    private Connection connection;

    public SqlitePlayerDataStorage(File dbFile, double defaultStartingEnergy, boolean defaultBossBar) {
        this.dbFile = dbFile;
        this.defaultStartingEnergy = defaultStartingEnergy;
        this.defaultBossBar = defaultBossBar;
    }

    @Override
    public synchronized void init() throws Exception {
        File parent = dbFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IllegalStateException("Konnte Datenbank-Ordner nicht erstellen: " + parent);
        }
        Class.forName("org.sqlite.JDBC");
        this.connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());

        try (Statement stmt = connection.createStatement()) {
            stmt.execute("PRAGMA journal_mode=WAL;");
            stmt.execute("PRAGMA synchronous=NORMAL;");
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS aether_players (
                        uuid TEXT PRIMARY KEY,
                        last_name TEXT NOT NULL,
                        artifact TEXT,
                        level INTEGER NOT NULL DEFAULT 1,
                        artifact_xp INTEGER NOT NULL DEFAULT 0,
                        energy REAL NOT NULL DEFAULT 50.0,
                        last_switch_ts INTEGER NOT NULL DEFAULT 0,
                        bossbar_enabled INTEGER NOT NULL DEFAULT 0
                    );
                    """);
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS aether_cooldowns (
                        uuid TEXT NOT NULL,
                        ability_key TEXT NOT NULL,
                        cooldown_until INTEGER NOT NULL,
                        PRIMARY KEY (uuid, ability_key)
                    );
                    """);
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS aether_quests (
                        uuid TEXT NOT NULL,
                        quest_id TEXT NOT NULL,
                        progress INTEGER NOT NULL DEFAULT 0,
                        completed INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY (uuid, quest_id)
                    );
                    """);
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS aether_biomes (
                        uuid TEXT NOT NULL,
                        biome_key TEXT NOT NULL,
                        PRIMARY KEY (uuid, biome_key)
                    );
                    """);
        }
    }

    @Override
    public synchronized Optional<PlayerProfile> load(UUID uuid) throws Exception {
        ensureOpen();
        PlayerProfile profile = null;

        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT last_name, artifact, level, artifact_xp, energy, last_switch_ts, bossbar_enabled FROM aether_players WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String name = rs.getString("last_name");
                    boolean bossBar = rs.getInt("bossbar_enabled") != 0;
                    profile = new PlayerProfile(uuid, name, defaultStartingEnergy, defaultBossBar);
                    String artifactRaw = rs.getString("artifact");
                    if (artifactRaw != null && !artifactRaw.isBlank()) {
                        ArtifactType.fromString(artifactRaw).ifPresent(profile::setArtifact);
                    }
                    profile.setLevel(rs.getInt("level"));
                    profile.setArtifactXp(rs.getInt("artifact_xp"));
                    profile.setEnergy(rs.getDouble("energy"), Double.MAX_VALUE);
                    profile.setLastSwitchTimestamp(rs.getLong("last_switch_ts"));
                    profile.setBossBarEnabled(bossBar);
                }
            }
        }

        if (profile == null) {
            return Optional.empty();
        }

        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT ability_key, cooldown_until FROM aether_cooldowns WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    profile.putCooldownRaw(rs.getString("ability_key"), rs.getLong("cooldown_until"));
                }
            }
        }

        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT quest_id, progress, completed FROM aether_quests WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String qId = rs.getString("quest_id");
                    profile.putQuestProgressRaw(qId, rs.getInt("progress"));
                    if (rs.getInt("completed") != 0) {
                        profile.addCompletedQuestRaw(qId);
                    }
                }
            }
        }

        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT biome_key FROM aether_biomes WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    profile.addDiscoveredBiomeRaw(rs.getString("biome_key"));
                }
            }
        }

        profile.setDirty(false);
        return Optional.of(profile);
    }

    @Override
    public synchronized void save(PlayerProfile profile) throws Exception {
        ensureOpen();
        boolean prevAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            String uuidStr = profile.getUuid().toString();
            try (PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO aether_players (uuid, last_name, artifact, level, artifact_xp, energy, last_switch_ts, bossbar_enabled)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT(uuid) DO UPDATE SET
                        last_name = excluded.last_name,
                        artifact = excluded.artifact,
                        level = excluded.level,
                        artifact_xp = excluded.artifact_xp,
                        energy = excluded.energy,
                        last_switch_ts = excluded.last_switch_ts,
                        bossbar_enabled = excluded.bossbar_enabled;
                    """)) {
                ps.setString(1, uuidStr);
                ps.setString(2, profile.getLastKnownName());
                ps.setString(3, profile.hasArtifact() ? profile.getArtifact().name() : null);
                ps.setInt(4, profile.getLevel());
                ps.setInt(5, profile.getArtifactXp());
                ps.setDouble(6, profile.getEnergy());
                ps.setLong(7, profile.getLastSwitchTimestamp());
                ps.setInt(8, profile.isBossBarEnabled() ? 1 : 0);
                ps.executeUpdate();
            }

            try (PreparedStatement delCd = connection.prepareStatement("DELETE FROM aether_cooldowns WHERE uuid = ?")) {
                delCd.setString(1, uuidStr);
                delCd.executeUpdate();
            }
            long now = System.currentTimeMillis();
            try (PreparedStatement insCd = connection.prepareStatement(
                    "INSERT INTO aether_cooldowns (uuid, ability_key, cooldown_until) VALUES (?, ?, ?)")) {
                for (Map.Entry<String, Long> entry : profile.getAllCooldowns().entrySet()) {
                    if (entry.getValue() > now) {
                        insCd.setString(1, uuidStr);
                        insCd.setString(2, entry.getKey());
                        insCd.setLong(3, entry.getValue());
                        insCd.addBatch();
                    }
                }
                insCd.executeBatch();
            }

            try (PreparedStatement delQ = connection.prepareStatement("DELETE FROM aether_quests WHERE uuid = ?")) {
                delQ.setString(1, uuidStr);
                delQ.executeUpdate();
            }
            try (PreparedStatement insQ = connection.prepareStatement(
                    "INSERT INTO aether_quests (uuid, quest_id, progress, completed) VALUES (?, ?, ?, ?)")) {
                for (Map.Entry<String, Integer> entry : profile.getAllQuestProgress().entrySet()) {
                    insQ.setString(1, uuidStr);
                    insQ.setString(2, entry.getKey());
                    insQ.setInt(3, entry.getValue());
                    insQ.setInt(4, profile.isQuestCompleted(entry.getKey()) ? 1 : 0);
                    insQ.addBatch();
                }
                for (String completed : profile.getCompletedQuests()) {
                    if (!profile.getAllQuestProgress().containsKey(completed)) {
                        insQ.setString(1, uuidStr);
                        insQ.setString(2, completed);
                        insQ.setInt(3, 0);
                        insQ.setInt(4, 1);
                        insQ.addBatch();
                    }
                }
                insQ.executeBatch();
            }

            try (PreparedStatement delB = connection.prepareStatement("DELETE FROM aether_biomes WHERE uuid = ?")) {
                delB.setString(1, uuidStr);
                delB.executeUpdate();
            }
            try (PreparedStatement insB = connection.prepareStatement(
                    "INSERT INTO aether_biomes (uuid, biome_key) VALUES (?, ?)")) {
                for (String biome : profile.getDiscoveredBiomes()) {
                    insB.setString(1, uuidStr);
                    insB.setString(2, biome);
                    insB.addBatch();
                }
                insB.executeBatch();
            }

            connection.commit();
            profile.setDirty(false);
        } catch (Exception ex) {
            connection.rollback();
            throw ex;
        } finally {
            connection.setAutoCommit(prevAutoCommit);
        }
    }

    @Override
    public synchronized List<EnergyLeaderboardEntry> getTopEnergy(int limit) throws Exception {
        ensureOpen();
        List<EnergyLeaderboardEntry> results = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT uuid, last_name, energy, level FROM aether_players ORDER BY energy DESC LIMIT ?")) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(new EnergyLeaderboardEntry(
                            UUID.fromString(rs.getString("uuid")),
                            rs.getString("last_name"),
                            rs.getDouble("energy"),
                            rs.getInt("level")
                    ));
                }
            }
        }
        return results;
    }

    @Override
    public synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
            connection = null;
        }
    }

    private void ensureOpen() throws SQLException {
        if (connection == null || connection.isClosed()) {
            throw new SQLException("SQLite-Verbindung ist nicht geöffnet.");
        }
    }
}
