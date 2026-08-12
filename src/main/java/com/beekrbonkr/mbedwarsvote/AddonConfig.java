package com.beekrbonkr.mbedwarsvote;

import de.marcely.bedwars.api.BedwarsAddon;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * Loads config.yml from the MBedwars add-ons data folder rather than Bukkit's default plugin folder.
 */
public final class AddonConfig {

    private final JavaPlugin plugin;
    private final BedwarsAddon addon;

    private FileConfiguration config;
    private File configFile;

    public AddonConfig(final JavaPlugin plugin, final BedwarsAddon addon) {
        this.plugin = plugin;
        this.addon = addon;
    }

    public void load() {
        final File folder = addon.getDataFolder();
        if (!folder.exists() && !folder.mkdirs()) {
            plugin.getLogger().warning("Failed to create addon data folder: " + folder.getAbsolutePath());
        }

        this.configFile = new File(folder, "config.yml");
        if (!configFile.exists()) {
            // One-time migration: older builds stored config under /plugins/<pluginName>/config.yml
            final File legacy = new File(plugin.getDataFolder(), "config.yml");
            if (legacy.exists()) {
                try {
                    Files.copy(legacy.toPath(), configFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    plugin.getLogger().info("Migrated config.yml to: " + configFile.getAbsolutePath());
                } catch (IOException e) {
                    plugin.getLogger().warning("Failed to migrate legacy config.yml, writing defaults instead: " + e.getMessage());
                    copyDefaultConfig();
                }
            } else {
                copyDefaultConfig();
            }
        }

        this.config = YamlConfiguration.loadConfiguration(configFile);
    }

    public FileConfiguration get() {
        return config;
    }

    public File getConfigFile() {
        return configFile;
    }

    private void copyDefaultConfig() {
        try (InputStream in = plugin.getResource("config.yml")) {
            if (in == null) {
                plugin.getLogger().warning("Missing bundled resource config.yml");
                return;
            }
            Files.copy(in, configFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to write default config.yml: " + e.getMessage());
        }
    }
}
