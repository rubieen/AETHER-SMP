package de.aethersmp.core;

import de.aethersmp.core.artifact.ArtifactType;
import de.aethersmp.core.playerdata.PlayerDataStorage;
import de.aethersmp.core.playerdata.PlayerProfile;
import de.aethersmp.core.playerdata.SqlitePlayerDataStorage;
import de.aethersmp.core.playerdata.YamlPlayerDataStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PlayerDataStorageTest {

    @TempDir
    Path tempDir;

    @Test
    void sqlitePersistsProfileAcrossRelogAndRanksTopEnergy() throws Exception {
        File dbFile = tempDir.resolve("test_aether.db").toFile();
        SqlitePlayerDataStorage storage = new SqlitePlayerDataStorage(dbFile, 50.0, false);
        storage.init();

        try {
            UUID uuid1 = UUID.randomUUID();
            UUID uuid2 = UUID.randomUUID();

            PlayerProfile p1 = new PlayerProfile(uuid1, "Aldric", 50.0, false);
            p1.setArtifact(ArtifactType.INFERNO);
            p1.setLevel(3);
            p1.setArtifactXp(620);
            p1.setEnergy(82.5, 100.0);
            long futureCd = System.currentTimeMillis() + 60_000L;
            p1.setCooldownUntil("INFERNO_ACTIVE_1", futureCd);
            p1.setQuestProgress("mob_hunt_starter", 15);
            p1.markQuestCompleted("mob_hunt_starter");
            p1.markBiomeDiscovered("minecraft:plains");
            storage.save(p1);

            PlayerProfile p2 = new PlayerProfile(uuid2, "Lyra", 50.0, true);
            p2.setArtifact(ArtifactType.SOLIS);
            p2.setLevel(5);
            p2.setEnergy(95.0, 100.0);
            storage.save(p2);

            Optional<PlayerProfile> reloadedOpt = storage.load(uuid1);
            assertTrue(reloadedOpt.isPresent());
            PlayerProfile reloaded = reloadedOpt.get();
            assertEquals("Aldric", reloaded.getLastKnownName());
            assertEquals(ArtifactType.INFERNO, reloaded.getArtifact());
            assertEquals(3, reloaded.getLevel());
            assertEquals(620, reloaded.getArtifactXp());
            assertEquals(82.5, reloaded.getEnergy(), 0.001);
            assertEquals(futureCd, reloaded.getCooldownUntil("INFERNO_ACTIVE_1"));
            assertTrue(reloaded.isQuestCompleted("mob_hunt_starter"));
            assertEquals(15, reloaded.getQuestProgress("mob_hunt_starter"));
            assertTrue(reloaded.hasDiscoveredBiome("minecraft:plains"));
            assertFalse(reloaded.isDirty());

            List<PlayerDataStorage.EnergyLeaderboardEntry> top = storage.getTopEnergy(5);
            assertEquals(2, top.size());
            assertEquals("Lyra", top.get(0).playerName());
            assertEquals("Aldric", top.get(1).playerName());
        } finally {
            storage.close();
        }
    }

    @Test
    void yamlStoragePersistsProfileReliably() throws Exception {
        File folder = tempDir.resolve("yaml_players").toFile();
        YamlPlayerDataStorage storage = new YamlPlayerDataStorage(folder, 50.0, false);
        storage.init();

        UUID uuid = UUID.randomUUID();
        PlayerProfile profile = new PlayerProfile(uuid, "Kaelen", 50.0, true);
        profile.setArtifact(ArtifactType.UMBRA);
        profile.setLevel(4);
        profile.setArtifactXp(1100);
        profile.setEnergy(44.0, 100.0);
        profile.markBiomeDiscovered("minecraft:deep_dark");
        storage.save(profile);

        Optional<PlayerProfile> loaded = storage.load(uuid);
        assertTrue(loaded.isPresent());
        assertEquals(ArtifactType.UMBRA, loaded.get().getArtifact());
        assertEquals(4, loaded.get().getLevel());
        assertEquals(1100, loaded.get().getArtifactXp());
        assertTrue(loaded.get().hasDiscoveredBiome("minecraft:deep_dark"));
    }
}
