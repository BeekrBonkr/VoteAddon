package com.beekrbonkr.mbedwarsvote;

import de.marcely.bedwars.api.GameAPI;
import de.marcely.bedwars.api.arena.Arena;
import de.marcely.bedwars.api.arena.ArenaStatus;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.*;

public final class VoteManager {

    private final VoteAddonPlugin plugin;
    private final Map<String, ActiveVote> activeVotes = new HashMap<>();
    private final Map<UUID, Long> lastActionMillis = new HashMap<>();

    public VoteManager(VoteAddonPlugin plugin) {
        this.plugin = plugin;
    }

    public synchronized boolean hasActiveVote(Arena arena) {
        return arena != null && activeVotes.containsKey(arena.getName());
    }

    public synchronized VoteSession getActiveSession(Arena arena) {
        final ActiveVote av = arena == null ? null : activeVotes.get(arena.getName());
        return av == null ? null : av.session;
    }

    public synchronized void shutdown() {
        for (ActiveVote av : activeVotes.values()) {
            if (av.task != null) av.task.cancel();
        }
        activeVotes.clear();
    }

    public void requestStartVote(Player initiator, Arena arena) {
        if (isOnCooldown(initiator)) return;

        if (arena == null) {
            msg(initiator, cfg("messages.no-arena"));
            return;
        }

        if (arena.getStatus() != ArenaStatus.LOBBY) {
            msg(initiator, cfg("messages.only-lobby"));
            return;
        }

        // Prevent votes when everyone is effectively on the same team.
        // This matches MBedwars' lobby countdown behavior (timer won't run until teams split).
        if (!hasAtLeastTwoTeamsWithPlayers(arena)) {
            msg(initiator, cfg("messages.need-two-teams"));
            return;
        }

        final FileConfiguration c = plugin.getAddonConfig();
        final boolean requirePerm = c.getBoolean("start-vote.require-permission-to-start", true);
        final String perm = c.getString("start-vote.permission", "mbedwarsvote.start");
        if (requirePerm && !initiator.hasPermission(perm)) {
            msg(initiator, cfg("messages.not-allowed"));
            return;
        }

        synchronized (this) {
            if (hasActiveVote(arena)) {
                msg(initiator, cfg("messages.already-running"));
                return;
            }
            beginVote(initiator, arena, VoteSession.Type.START_MATCH, null);
        }
    }

    public void requestKickVote(Player initiator, Arena arena, Player target) {
        if (isOnCooldown(initiator)) return;

        if (arena == null) {
            msg(initiator, cfg("messages.no-arena"));
            return;
        }

        if (!(arena.getStatus() == ArenaStatus.LOBBY || arena.getStatus() == ArenaStatus.RUNNING)) {
            msg(initiator, cfg("messages.only-running-or-lobby"));
            return;
        }

        // No votes when the arena effectively only has one team populated.
        if (!hasAtLeastTwoTeamsWithPlayers(arena)) {
            msg(initiator, cfg("messages.need-two-teams"));
            return;
        }

        if (target == null || !arena.getPlayers().contains(target)) {
            msg(initiator, cfg("messages.target-not-found"));
            return;
        }

        if (initiator.getUniqueId().equals(target.getUniqueId())) {
            msg(initiator, cfg("messages.cannot-kick-self"));
            return;
        }

        final FileConfiguration c = plugin.getAddonConfig();
        final boolean requirePerm = c.getBoolean("kick-vote.require-permission-to-start", false);
        final String perm = c.getString("kick-vote.permission", "mbedwarsvote.kick.start");
        if (requirePerm && !initiator.hasPermission(perm)) {
            msg(initiator, cfg("messages.not-allowed"));
            return;
        }

        synchronized (this) {
            if (hasActiveVote(arena)) {
                msg(initiator, cfg("messages.already-running"));
                return;
            }
            beginVote(initiator, arena, VoteSession.Type.KICK_PLAYER, target.getUniqueId());
        }
    }

    public void castVote(Player voter, boolean yes) {
        if (isOnCooldown(voter)) return;

        final Arena arena = GameAPI.get().getArenaByPlayer(voter);
        if (arena == null) {
            msg(voter, cfg("messages.no-arena"));
            return;
        }

        final VoteSession session;
        synchronized (this) {
            session = getActiveSession(arena);
        }
        if (session == null) {
            msg(voter, cfg("messages.no-vote"));
            return;
        }

        if (!arena.getPlayers().contains(voter)) {
            msg(voter, "&cOnly players currently playing in the arena can vote.");
            return;
        }

        // Record vote
        synchronized (this) {
            session.setVote(voter.getUniqueId(), yes);
        }

        msg(voter, yes ? cfg("messages.you-voted-yes") : cfg("messages.you-voted-no"));

        // Broadcast updated status + buttons
        broadcastStatus(session, true);

        // Check for pass
        evaluate(session);
    }

    public void cancelVote(Arena arena, String reason) {
        if (arena == null) return;

        final ActiveVote av;
        synchronized (this) {
            av = activeVotes.remove(arena.getName());
        }
        if (av == null) return;

        if (av.task != null) av.task.cancel();
        broadcast(arena, cfg("messages.vote-cancelled").replace("%reason%", reason));
    }

    private void beginVote(Player initiator, Arena arena, VoteSession.Type type, UUID kickTarget) {
        final FileConfiguration c = plugin.getAddonConfig();
        final int duration = Math.max(5, c.getInt("vote-duration-seconds", 20));
        final int totalPlayers = arena.getPlayers().size();

        final double percent = clamp01(
                type == VoteSession.Type.START_MATCH
                        ? c.getDouble("start-vote.required-yes-percent", 0.66)
                        : c.getDouble("kick-vote.required-yes-percent", 0.75)
        );
        int requiredYes = (int) Math.ceil(totalPlayers * percent);
        if (requiredYes <= 0) requiredYes = 1;

        final VoteSession session = new VoteSession(
                arena,
                type,
                initiator.getUniqueId(),
                kickTarget,
                totalPlayers,
                requiredYes,
                duration
        );

        // Auto-cast YES for initiator (common UX)
        session.setVote(initiator.getUniqueId(), true);

        final BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> tick(session), 0L, 20L);

        synchronized (this) {
            activeVotes.put(arena.getName(), new ActiveVote(session, task));
        }

        // Broadcast start message + buttons
        if (type == VoteSession.Type.START_MATCH) {
            broadcastWithButtons(arena,
                    cfg("messages.start-begin").replace("%player%", initiator.getName()),
                    false
            );
        } else {
            final Player target = Bukkit.getPlayer(kickTarget);
            final String targetName = target != null ? target.getName() : "that player";
            broadcastWithButtons(arena,
                    cfg("messages.kick-begin")
                            .replace("%player%", initiator.getName())
                            .replace("%target%", targetName),
                    false
            );
        }

        // Initial status line
        broadcastStatus(session, false);

        // If initiator alone already satisfies threshold
        evaluate(session);
    }

    private void tick(VoteSession session) {
        final Arena arena = session.getArena();
        if (arena == null || !arena.exists()) {
            cancelVote(arena, "arena no longer exists");
            return;
        }

        // If team distribution collapses (everyone on one team), cancel votes.
        if (!hasAtLeastTwoTeamsWithPlayers(arena)) {
            cancelVote(arena, "players are all on the same team");
            return;
        }

        // If arena changed state, don't keep votes around
        if (!(arena.getStatus() == ArenaStatus.LOBBY || arena.getStatus() == ArenaStatus.RUNNING)) {
            cancelVote(arena, "arena state changed");
            return;
        }

        // Kick target invalidation (in case MBedwars doesn't fire a quit event for some transitions)
        if (session.getType() == VoteSession.Type.KICK_PLAYER && session.getKickTarget() != null) {
            final Player t = Bukkit.getPlayer(session.getKickTarget());
            if (t == null || !arena.getPlayers().contains(t)) {
                cancelVote(arena, "kick target is no longer in the arena");
                return;
            }
        }

        // Actionbar status
        if (plugin.getAddonConfig().getBoolean("actionbar.enabled", true)) {
            final Component ab = buildActionbar(session);
            for (Player p : arena.getPlayers()) {
                p.sendActionBar(ab);
            }
        }

        // Time
        session.decrementSeconds();
        if (session.getSecondsRemaining() <= 0) {
            // Expired
            synchronized (this) {
                final ActiveVote av = activeVotes.remove(arena.getName());
                if (av != null && av.task != null) av.task.cancel();
            }
            broadcast(arena, cfg("messages.vote-expired"));
        }
    }

    private void evaluate(VoteSession session) {
        final Arena arena = session.getArena();
        if (arena == null || !arena.exists()) return;

        final int yes = session.getYesCount();
        final int requiredYes = session.getRequiredYes();

        if (yes < requiredYes) return;

        // Passed
        synchronized (this) {
            final ActiveVote av = activeVotes.remove(arena.getName());
            if (av != null && av.task != null) av.task.cancel();
        }

        if (session.getType() == VoteSession.Type.START_MATCH) {
            broadcast(arena, cfg("messages.vote-passed-start"));

            // Start via configurable console command (requested behavior)
            if (arena.getStatus() != ArenaStatus.LOBBY) {
                broadcast(arena, "&cFailed to start the match (arena is no longer in the lobby).");
                return;
            }

            final String cmdTemplate = plugin.getAddonConfig().getString(
                    "start-vote.start-command",
                    "bw debug 13 %arena%"
            );
            final String cmd = (cmdTemplate == null ? "" : cmdTemplate)
                    .replace("%arena%", arena.getName())
                    .trim();

            if (cmd.isEmpty()) {
                broadcast(arena, "&cStart command is empty. Check config.yml (start-vote.start-command).");
                return;
            }

            final String dispatch = cmd.startsWith("/") ? cmd.substring(1) : cmd;
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), dispatch);
        } else {
            final UUID targetId = session.getKickTarget();
            final Player target = targetId == null ? null : Bukkit.getPlayer(targetId);
            final String targetName = target != null ? target.getName() : "that player";

            broadcast(arena, cfg("messages.vote-passed-kick").replace("%target%", targetName));

            if (target != null && arena.getPlayers().contains(target)) {
                arena.kickPlayer(target); // default reason is KickReason.PLUGIN
            }
        }
    }

    private void broadcastStatus(VoteSession session, boolean includeButtons) {
        final Arena arena = session.getArena();
        if (arena == null) return;

        final String line = statusLine(session);
        if (includeButtons) {
            broadcastWithButtons(arena, line, false);
        } else {
            broadcast(arena, line);
        }
    }

    private String statusLine(VoteSession session) {
        final String kind = (session.getType() == VoteSession.Type.START_MATCH) ? "Start" : "Kick";
        final int yes = session.getYesCount();
        final int no = session.getNoCount();

        return "&7Vote &f" + kind + "&7: "
                + "&a" + yes + "&7/&a" + session.getRequiredYes() + "&7 yes "
                + "&8(&c" + no + " no&8)"
                + "&7 - &f" + session.getSecondsRemaining() + "s";
    }

    private Component buildActionbar(VoteSession session) {
        final int yes = session.getYesCount();
        final int no = session.getNoCount();
        final String kind = (session.getType() == VoteSession.Type.START_MATCH) ? "Start" : "Kick";

        String extra = "";
        if (session.getType() == VoteSession.Type.KICK_PLAYER && session.getKickTarget() != null) {
            final Player t = Bukkit.getPlayer(session.getKickTarget());
            if (t != null) extra = " " + t.getName();
        }

        return Component.text("Vote " + kind + extra + ": ", NamedTextColor.GRAY)
                .append(Component.text(yes, NamedTextColor.GREEN))
                .append(Component.text("/", NamedTextColor.DARK_GRAY))
                .append(Component.text(session.getRequiredYes(), NamedTextColor.GREEN))
                .append(Component.text(" yes ", NamedTextColor.GRAY))
                .append(Component.text("(" + no + " no)", NamedTextColor.RED))
                .append(Component.text(" • " + session.getSecondsRemaining() + "s", NamedTextColor.GRAY));
    }

    private void broadcast(Arena arena, String legacyMessage) {
        final Component msg = TextUtil.colorize(legacy(prefix() + legacyMessage));
        for (Player p : arena.getPlayers()) {
            p.sendMessage(msg);
        }
    }

    private void broadcastWithButtons(Arena arena, String legacyMessage, boolean messageAlreadyHasPrefix) {
        final String full = messageAlreadyHasPrefix ? legacyMessage : prefix() + legacyMessage;
        final Component base = TextUtil.colorize(legacy(full));
        final Component buttons = Component.space()
                .append(TextUtil.clickableButton("[YES]", NamedTextColor.GREEN, "/vote yes", "Vote YES"))
                .append(Component.space())
                .append(TextUtil.clickableButton("[NO]", NamedTextColor.RED, "/vote no", "Vote NO"));

        for (Player p : arena.getPlayers()) {
            p.sendMessage(base.append(buttons));
        }
    }

    private void msg(Player player, String legacyMessage) {
        player.sendMessage(TextUtil.colorize(legacy(prefix() + legacyMessage)));
    }

    /**
     * Debounces rapid-fire /vote actions (spam-clicking the menu or command) so a single
     * player can't flood the arena with repeated vote-status broadcasts.
     */
    private boolean isOnCooldown(Player player) {
        final int cooldownMillis = plugin.getAddonConfig().getInt("spam-protection.cooldown-millis", 500);
        if (cooldownMillis <= 0) return false;

        final UUID id = player.getUniqueId();
        final long now = System.currentTimeMillis();

        synchronized (this) {
            final Long last = lastActionMillis.get(id);
            if (last != null && now - last < cooldownMillis) {
                return true;
            }
            lastActionMillis.put(id, now);
        }
        return false;
    }

    private String prefix() {
        return cfg("messages.prefix");
    }

    private String cfg(String path) {
        return plugin.getAddonConfig().getString(path, "");
    }

    /**
     * Returns true if at least 2 distinct teams currently have players.
     * Implemented defensively via reflection to tolerate small API differences between MBedwars versions.
     */
    private boolean hasAtLeastTwoTeamsWithPlayers(Arena arena) {
        try {
            // Preferred: Arena#getTeamsWithPlayers()
            final var m = arena.getClass().getMethod("getTeamsWithPlayers");
            final Object res = m.invoke(arena);
            if (res instanceof java.util.Collection<?> col) {
                return col.size() >= 2;
            }
        } catch (Throwable ignored) {
        }

        try {
            // Fallback: derive teams by asking the arena for each player's team
            final java.util.Set<Object> teams = new java.util.HashSet<>();
            for (Player p : arena.getPlayers()) {
                final Object team = tryGetTeamForPlayer(arena, p);
                if (team != null) teams.add(team);
                if (teams.size() >= 2) return true;
            }
            return teams.size() >= 2;
        } catch (Throwable ignored) {
        }

        // Last resort: if we cannot determine teams, be conservative and DISALLOW votes
        // (otherwise we'd allow votes in the exact scenario you're trying to prevent).
        plugin.getLogger().warning("Could not determine team distribution for arena '" + arena.getName() + "'. Blocking votes.");
        return false;
    }

    private Object tryGetTeamForPlayer(Arena arena, Player p) {
        final String[] methodNames = {
                "getTeamByPlayer",
                "getTeamOfPlayer",
                "getTeam",
                "getTeamOf"
        };
        for (String name : methodNames) {
            try {
                final var m = arena.getClass().getMethod(name, Player.class);
                return m.invoke(arena, p);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static double clamp01(double v) {
        if (Double.isNaN(v)) return 0.0;
        return Math.max(0.0, Math.min(1.0, v));
    }

    private static String legacy(String s) {
        return s == null ? "" : s;
    }

    private static final class ActiveVote {
        final VoteSession session;
        final BukkitTask task;

        ActiveVote(VoteSession session, BukkitTask task) {
            this.session = session;
            this.task = task;
        }
    }
}
