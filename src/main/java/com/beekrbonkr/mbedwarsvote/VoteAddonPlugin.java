package com.beekrbonkr.mbedwarsvote;

import de.marcely.bedwars.api.BedwarsAddon;
import de.marcely.bedwars.api.BedwarsAPI;
import de.marcely.bedwars.api.GameAPI;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class VoteAddonPlugin extends JavaPlugin {

    // MBedwars API version check (from MBedwars wiki table)
    private static final int SUPPORTED_API_VERSION = 206; // 5.5.6
    private static final String SUPPORTED_VERSION_NAME = "5.5.6";

    private VoteManager voteManager;
    private VoteMenu voteMenu;

    /** MBedwars addon wrapper (gives us the /plugins/MBedwars/add-ons/<addon>/ data folder) */
    private BedwarsAddon bedwarsAddon;

    /** Config stored under the MBedwars add-ons directory */
    private AddonConfig addonConfig;

    @Override
    public void onEnable() {
        if (!ensureSupportedMBedwarsVersion()) {
            return;
        }

        // Register as an MBedwars addon so our config lives in /plugins/MBedwars/add-ons/<addon>/
        this.bedwarsAddon = new VoteBedwarsAddon(this);
        try {
            if (!this.bedwarsAddon.register()) {
                getLogger().warning("Failed to register addon with MBedwars (name conflict?). Disabling.");
                Bukkit.getPluginManager().disablePlugin(this);
                return;
            }
        } catch (Exception e) {
            getLogger().warning("Failed to register addon with MBedwars: " + e.getMessage());
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        this.addonConfig = new AddonConfig(this, bedwarsAddon);
        this.addonConfig.load();

        this.voteManager = new VoteManager(this);
        this.voteMenu = new VoteMenu(this, voteManager);

        // Bukkit listeners
        Bukkit.getPluginManager().registerEvents(voteMenu, this);
        Bukkit.getPluginManager().registerEvents(new VoteEventListener(this, voteManager), this);

        // Command
        final VoteCommand cmd = new VoteCommand(this, voteManager, voteMenu);
        if (getCommand("vote") != null) {
            getCommand("vote").setExecutor(cmd);
            getCommand("vote").setTabCompleter(cmd);
        } else {
            getLogger().warning("Command 'vote' missing from plugin.yml - commands won't work.");
        }

        // Register lobby hotbar handler once MBedwars is ready
        BedwarsAPI.onReady(() -> {
            final String handlerId = getAddonConfig().getString("ui.lobby-hotbar-handler-id", "vote_menu");
            GameAPI.get().registerLobbyItemHandler(new VoteLobbyItemHandler(this, handlerId, voteMenu));
            getLogger().info("Registered MBedwars lobby hotbar handler: " + handlerId);
        });
    }

    @Override
    public void onDisable() {
        if (voteManager != null) {
            voteManager.shutdown();
        }

        try {
            if (bedwarsAddon != null && bedwarsAddon.isRegistered()) {
                bedwarsAddon.unregister();
            }
        } catch (Throwable ignored) {
            // Don't block shutdown
        }
    }

    /**
     * Returns the config that lives in /plugins/MBedwars/add-ons/<addon>/config.yml
     */
    public FileConfiguration getAddonConfig() {
        return addonConfig.get();
    }

    public BedwarsAddon getBedwarsAddon() {
        return bedwarsAddon;
    }

    private boolean ensureSupportedMBedwarsVersion() {
        try {
            final Class<?> apiClass = Class.forName("de.marcely.bedwars.api.BedwarsAPI");
            final int apiVersion = (int) apiClass.getMethod("getAPIVersion").invoke(null);
            if (apiVersion < SUPPORTED_API_VERSION) {
                throw new IllegalStateException("MBedwars API too old: " + apiVersion);
            }
            return true;
        } catch (Exception e) {
            getLogger().warning("Sorry, your installed version of MBedwars is not supported. Please install at least v" + SUPPORTED_VERSION_NAME);
            Bukkit.getPluginManager().disablePlugin(this);
            return false;
        }
    }
}
