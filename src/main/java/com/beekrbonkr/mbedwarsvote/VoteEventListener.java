package com.beekrbonkr.mbedwarsvote;

import de.marcely.bedwars.api.event.arena.ArenaRegenerationStartEvent;
import de.marcely.bedwars.api.event.arena.ArenaStatusChangeEvent;
import de.marcely.bedwars.api.event.arena.RoundEndEvent;
import de.marcely.bedwars.api.event.arena.RoundStartEvent;
import de.marcely.bedwars.api.event.player.PlayerJoinArenaEvent;
import de.marcely.bedwars.api.event.player.PlayerQuitArenaEvent;
import de.marcely.bedwars.api.event.player.PlayerTeamChangeEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

public final class VoteEventListener implements Listener {

    private final Plugin plugin;
    private final VoteManager voteManager;

    public VoteEventListener(Plugin plugin, VoteManager voteManager) {
        this.plugin = plugin;
        this.voteManager = voteManager;
    }

    @EventHandler
    public void onPlayerJoinArena(PlayerJoinArenaEvent e) {
        voteManager.cancelVote(e.getArena(), "a player joined");
    }

    @EventHandler
    public void onPlayerQuitArena(PlayerQuitArenaEvent e) {
        voteManager.cancelVote(e.getArena(), "a player left");
    }

    @EventHandler
    public void onPlayerTeamChange(PlayerTeamChangeEvent e) {
        voteManager.cancelVote(e.getArena(), "a player switched teams");
    }

    @EventHandler
    public void onArenaStatusChange(ArenaStatusChangeEvent e) {
        // Any big state change should end votes (e.g. lobby -> running, running -> end)
        voteManager.cancelVote(e.getArena(), "arena state changed");
    }

    @EventHandler
    public void onRoundStart(RoundStartEvent e) {
        voteManager.cancelVote(e.getArena(), "round started");
    }

    @EventHandler
    public void onRoundEnd(RoundEndEvent e) {
        voteManager.cancelVote(e.getArena(), "round ended");
    }

    @EventHandler
    public void onRegenStart(ArenaRegenerationStartEvent e) {
        voteManager.cancelVote(e.getArena(), "arena regenerating");
    }

    @EventHandler
    public void onPlayerQuitServer(PlayerQuitEvent e) {
        voteManager.forgetPlayer(e.getPlayer().getUniqueId());

        // In case MBedwars doesn't fire a quit arena event due to disconnect timing.
        // We'll attempt to cancel any vote in their arena.
        try {
            final var arena = de.marcely.bedwars.api.GameAPI.get().getArenaByPlayer(e.getPlayer());
            if (arena != null) voteManager.cancelVote(arena, "a player disconnected");
        } catch (Throwable ignored) {
        }
    }
}
