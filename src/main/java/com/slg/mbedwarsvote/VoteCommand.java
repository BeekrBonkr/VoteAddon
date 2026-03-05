package com.slg.mbedwarsvote;

import de.marcely.bedwars.api.GameAPI;
import de.marcely.bedwars.api.arena.Arena;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class VoteCommand implements CommandExecutor, TabCompleter {

    private final VoteAddonPlugin plugin;
    private final VoteManager voteManager;
    private final VoteMenu voteMenu;

    public VoteCommand(VoteAddonPlugin plugin, VoteManager voteManager, VoteMenu voteMenu) {
        this.plugin = plugin;
        this.voteManager = voteManager;
        this.voteMenu = voteMenu;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }

        final Arena arena = GameAPI.get().getArenaByPlayer(player);
        if (arena == null) {
            player.sendMessage(TextUtil.colorize(plugin.getAddonConfig().getString("messages.prefix", "") + plugin.getAddonConfig().getString("messages.no-arena", "&cYou must be in an arena.")));
            return true;
        }

        if (args.length == 0) {
            voteMenu.openMain(player, arena);
            return true;
        }

        final String sub = args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "menu" -> {
                voteMenu.openMain(player, arena);
                return true;
            }
            case "start" -> {
                voteManager.requestStartVote(player, arena);
                return true;
            }
            case "kick" -> {
                if (args.length < 2) {
                    player.sendMessage(TextUtil.colorize(plugin.getAddonConfig().getString("messages.prefix", "") + "&cUsage: /vote kick <player>"));
                    return true;
                }
                final String targetName = args[1];

                Player target = null;
                for (Player p : arena.getPlayers()) {
                    if (p.getName().equalsIgnoreCase(targetName)) {
                        target = p;
                        break;
                    }
                }
                voteManager.requestKickVote(player, arena, target);
                return true;
            }
            case "yes" -> {
                voteManager.castVote(player, true);
                return true;
            }
            case "no" -> {
                voteManager.castVote(player, false);
                return true;
            }
            default -> {
                voteMenu.openMain(player, arena);
                return true;
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) return List.of();

        final Arena arena = GameAPI.get().getArenaByPlayer(player);

        if (args.length == 1) {
            return filter(args[0], List.of("menu", "start", "kick", "yes", "no"));
        }

        if (args.length == 2 && "kick".equalsIgnoreCase(args[0])) {
            if (arena == null) return List.of();
            final List<String> names = new ArrayList<>();
            for (Player p : arena.getPlayers()) names.add(p.getName());
            return filter(args[1], names);
        }

        return List.of();
    }

    private static List<String> filter(String prefix, List<String> options) {
        final String p = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        final List<String> out = new ArrayList<>();
        for (String o : options) {
            if (o.toLowerCase(Locale.ROOT).startsWith(p)) out.add(o);
        }
        return out;
    }
}
