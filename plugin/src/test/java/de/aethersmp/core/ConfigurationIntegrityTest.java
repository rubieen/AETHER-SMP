package de.aethersmp.core;

import de.aethersmp.core.ability.AbilitySlot;
import de.aethersmp.core.artifact.ArtifactType;
import de.aethersmp.core.item.AetherItemType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConfigurationIntegrityTest {

    @Test
    void allYamlResourcesLoadWithoutErrors() {
        for (String name : List.of("plugin.yml", "config.yml", "artifacts.yml", "abilities.yml", "messages.yml", "quests.yml")) {
            YamlConfiguration cfg = loadResourceYaml(name);
            assertFalse(cfg.getKeys(false).isEmpty(), "Leere YAML-Datei: " + name);
        }
    }

    @Test
    void allArtifactsLevelsAndAbilitiesAreConfigured() {
        YamlConfiguration artifacts = loadResourceYaml("artifacts.yml");
        YamlConfiguration abilities = loadResourceYaml("abilities.yml");

        for (int lvl = 1; lvl <= 5; lvl++) {
            ConfigurationSection lvlSec = artifacts.getConfigurationSection("levels." + lvl);
            assertNotNull(lvlSec, "Fehlende Level-Definition: " + lvl);
            ConfigurationSection mats = lvlSec.getConfigurationSection("materials");
            if (mats != null) {
                for (String key : mats.getKeys(false)) {
                    assertTrue(AetherItemType.fromId(key).isPresent(), "Unbekanntes Material in Level " + lvl + ": " + key);
                }
            }
        }

        for (ArtifactType type : ArtifactType.values()) {
            assertNotNull(artifacts.getConfigurationSection("artifacts." + type.name()), "Fehlende Artefakt-Config: " + type);
            for (AbilitySlot slot : AbilitySlot.values()) {
                ConfigurationSection abSec = abilities.getConfigurationSection("artifacts." + type.name() + "." + slot.getConfigKey());
                assertNotNull(abSec, "Fehlende Fähigkeit " + slot + " für " + type);
                assertNotNull(abSec.getString("name"));
                if (slot != AbilitySlot.PASSIVE) {
                    assertTrue(abSec.getDouble("cooldown-seconds", 0.0) > 0.0, "Fehlende Abklingzeit für " + type + "." + slot);
                    assertFalse(abSec.contains("energy-cost"), "Fähigkeit darf keine Energiekosten besitzen: " + type + "." + slot);
                }
            }
        }
    }

    private YamlConfiguration loadResourceYaml(String fileName) {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(fileName)) {
            assertNotNull(in, "Resource nicht gefunden: " + fileName);
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (Exception ex) {
            fail("Konnte " + fileName + " nicht laden: " + ex.getMessage());
            return new YamlConfiguration();
        }
    }
}
