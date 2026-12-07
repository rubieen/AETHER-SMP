package de.aethersmp.core.config;

import de.aethersmp.core.AetherSMP;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Verwaltet sämtliche Konfigurationsdateien (config, artifacts, abilities, messages, quests)
 * sowie MiniMessage-Formatierung.
 */
public final class ConfigManager {

    private final AetherSMP plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private FileConfiguration artifactsConfig;
    private FileConfiguration abilitiesConfig;
    private FileConfiguration messagesConfig;
    private FileConfiguration questsConfig;

    public ConfigManager(AetherSMP plugin) {
        this.plugin = plugin;
    }

    public void loadAll() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();

        artifactsConfig = loadCustomConfig("artifacts.yml");
        abilitiesConfig = loadCustomConfig("abilities.yml");
        messagesConfig = loadCustomConfig("messages.yml");
        questsConfig = loadCustomConfig("quests.yml");
    }

    private FileConfiguration loadCustomConfig(String fileName) {
        File file = new File(plugin.getDataFolder(), fileName);
        if (!file.exists()) {
            plugin.saveResource(fileName, false);
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        try (InputStream defaultStream = plugin.getResource(fileName)) {
            if (defaultStream != null) {
                YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(defaultStream, StandardCharsets.UTF_8));
                config.setDefaults(defaults);
                config.options().copyDefaults(true);
                try {
                    config.save(file);
                } catch (IOException e) {
                    plugin.getLogger().warning("Konnte Defaults für " + fileName + " nicht speichern: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Fehler beim Lesen von Default-" + fileName + ": " + e.getMessage());
        }
        return config;
    }

    public FileConfiguration getMainConfig() {
        return plugin.getConfig();
    }

    public FileConfiguration getArtifactsConfig() {
        return artifactsConfig;
    }

    public FileConfiguration getAbilitiesConfig() {
        return abilitiesConfig;
    }

    public FileConfiguration getMessagesConfig() {
        return messagesConfig;
    }

    public FileConfiguration getQuestsConfig() {
        return questsConfig;
    }

    public Component parse(String miniMessageText) {
        return miniMessage.deserialize(miniMessageText)
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public Component getMessage(String path) {
        return getMessage(path, Map.of());
    }

    public Component getMessage(String path, Map<String, String> placeholders) {
        String prefix = messagesConfig.getString("prefix", "<gray>[AETHER] ");
        String raw = messagesConfig.getString(path, "<red>Fehlende Nachricht: " + path);
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            raw = raw.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return parse(prefix + raw);
    }

    public Component getRawMessage(String path, Map<String, String> placeholders) {
        String raw = messagesConfig.getString(path, "<red>Fehlende Nachricht: " + path);
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            raw = raw.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return parse(raw);
    }

    public void send(CommandSender sender, String path) {
        sender.sendMessage(getMessage(path));
    }

    public void send(CommandSender sender, String path, Map<String, String> placeholders) {
        sender.sendMessage(getMessage(path, placeholders));
    }
}
