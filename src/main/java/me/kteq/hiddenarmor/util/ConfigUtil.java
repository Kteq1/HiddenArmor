package me.kteq.hiddenarmor.util;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class ConfigUtil {
    /** Parse into a fresh object. Bukkit's loadConfiguration helper falls back to an empty
     * configuration on errors, which can silently re-enable default permissions. */
    public static FileConfiguration readSettings(Plugin plugin) throws IOException, InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.load(new File(plugin.getDataFolder(), "config.yml"));
        for (String key : Arrays.asList("invisibility-potion", "ignore", "default-permissions", "locale")) {
            if (config.contains(key) && !config.isConfigurationSection(key)) {
                throw new InvalidConfigurationException("Expected a section at " + key);
            }
        }
        for (String key : Arrays.asList("invisibility-potion.always-hide-gear", "ignore.leather-armor",
                "ignore.turtle-helmet", "ignore.elytra", "default-permissions.toggle",
                "default-permissions.toggle-other")) {
            if (config.contains(key) && !config.isBoolean(key)) {
                throw new InvalidConfigurationException("Expected true or false at " + key);
            }
        }
        if (config.contains("ignore.worlds") && (!config.isList("ignore.worlds")
                || !config.getList("ignore.worlds").stream().allMatch(String.class::isInstance))) {
            throw new InvalidConfigurationException("Expected a list of world names at ignore.worlds");
        }
        if (config.contains("locale.default-locale") && !config.isString("locale.default-locale")) {
            throw new InvalidConfigurationException("Expected a language name at locale.default-locale");
        }

        YamlConfiguration defaults = new YamlConfiguration();
        try (InputStream stream = plugin.getResource("config.yml")) {
            if (stream == null) throw new IOException("Missing bundled config.yml");
            defaults.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        }
        config.setDefaults(defaults);
        return config;
    }

    public static FileConfiguration getYamlConfiguration(Plugin plugin, String path) {
        File customConfigFile = new File(plugin.getDataFolder() + path);
        if (!customConfigFile.exists()) {
            if (plugin.getResource(path) == null) {
                return null;
            }

            customConfigFile.getParentFile().mkdirs();
            plugin.saveResource(path, false);
        }

        return YamlConfiguration.loadConfiguration(customConfigFile);
    }

    public static FileConfiguration getYamlConfiguration(File customConfigFile) {
        if (!customConfigFile.exists()) {
                return null;
        }

        return YamlConfiguration.loadConfiguration(customConfigFile);
    }
}
