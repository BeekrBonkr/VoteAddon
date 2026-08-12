package com.beekrbonkr.mbedwarsvote;

import de.marcely.bedwars.api.BedwarsAddon;
import org.bukkit.plugin.Plugin;

/**
 * Registers this plugin as an MBedwars addon so our data folder becomes:
 * /plugins/MBedwars/add-ons/<addonName>/
 */
public final class VoteBedwarsAddon extends BedwarsAddon {

    public VoteBedwarsAddon(final Plugin plugin) {
        super(plugin);
    }

    // Keeping defaults is ideal here:
    // - getName() will strip "MBedwars_" from the plugin name, which yields "VoteAddon"
    // - getDataFolder() will point into MBedwars' add-ons folder
}
