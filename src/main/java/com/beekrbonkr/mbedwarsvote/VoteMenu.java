package com.beekrbonkr.mbedwarsvote;

import de.marcely.bedwars.api.GameAPI;
import de.marcely.bedwars.api.arena.Arena;
import de.marcely.bedwars.api.arena.ArenaStatus;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;

public final class VoteMenu implements Listener {

    private final VoteAddonPlugin plugin;
    private final VoteManager voteManager;

    public VoteMenu(VoteAddonPlugin plugin, VoteManager voteManager) {
        this.plugin = plugin;
        this.voteManager = voteManager;
    }

    public void openMain(Player player, Arena arena) {
        final FileConfiguration c = plugin.getAddonConfig();
        final String title = c.getString("ui.gui.title", "&8Vote");
        final Inventory inv = Bukkit.createInventory(new VoteMenuHolder(MenuType.MAIN, arena.getName()), 27, TextUtil.colorize(title));

        final boolean twoTeams = hasAtLeastTwoTeamsWithPlayers(arena);

        // Start vote
        final boolean canStart = arena.getStatus() == ArenaStatus.LOBBY
                && (!c.getBoolean("start-vote.require-permission-to-start", true)
                || player.hasPermission(c.getString("start-vote.permission", "mbedwarsvote.start")))
                && !voteManager.hasActiveVote(arena)
                && twoTeams;

        inv.setItem(11, item(
                canStart ? Material.EMERALD_BLOCK : Material.GRAY_DYE,
                canStart ? "&aStart match vote" : "&7Start match vote",
                List.of(
                        "&7Start a vote to force-start the match.",
                        "",
                        !twoTeams ? c.getString("messages.need-two-teams", "&cNeed players on 2+ teams to vote.")
                                : (canStart ? "&eClick to start" : "&8Not available")
                )
        ));

        // Vote yes / no
        final VoteSession session = voteManager.getActiveSession(arena);
        final boolean hasVote = session != null;

        inv.setItem(13, item(
                hasVote ? Material.LIME_WOOL : Material.GRAY_DYE,
                hasVote ? "&aVote YES" : "&7Vote YES",
                List.of(
                        "&7Vote YES on the current vote.",
                        "",
                        hasVote ? "&eClick to vote" : "&8No active vote"
                )
        ));
        inv.setItem(15, item(
                hasVote ? Material.RED_WOOL : Material.GRAY_DYE,
                hasVote ? "&cVote NO" : "&7Vote NO",
                List.of(
                        "&7Vote NO on the current vote.",
                        "",
                        hasVote ? "&eClick to vote" : "&8No active vote"
                )
        ));

        // Kick menu
        final boolean canKickStart = (arena.getStatus() == ArenaStatus.LOBBY || arena.getStatus() == ArenaStatus.RUNNING)
                && !voteManager.hasActiveVote(arena)
                && twoTeams;
        inv.setItem(22, item(
                canKickStart ? Material.BARRIER : Material.GRAY_DYE,
                canKickStart ? "&cVote kick..." : "&7Vote kick...",
                List.of(
                        "&7Start a vote to kick a player.",
                        "",
                        !twoTeams ? c.getString("messages.need-two-teams", "&cNeed players on 2+ teams to vote.")
                                : (canKickStart ? "&eClick to pick a player" : "&8Not available")
                )
        ));

        player.openInventory(inv);
    }

    private boolean hasAtLeastTwoTeamsWithPlayers(Arena arena) {
        // Mirror VoteManager's check (reflection-based so we don't hard-depend on a single API method name).
        try {
            final var m = arena.getClass().getMethod("getTeamsWithPlayers");
            final Object res = m.invoke(arena);
            if (res instanceof java.util.Collection<?> col) {
                return col.size() >= 2;
            }
        } catch (Throwable ignored) {
        }

        try {
            final java.util.Set<Object> teams = new java.util.HashSet<>();
            for (Player p : arena.getPlayers()) {
                final Object team = tryGetTeamForPlayer(arena, p);
                if (team != null) teams.add(team);
                if (teams.size() >= 2) return true;
            }
            return teams.size() >= 2;
        } catch (Throwable ignored) {
        }
        return false;
    }

    private Object tryGetTeamForPlayer(Arena arena, Player p) {
        final String[] methodNames = {"getTeamByPlayer", "getTeamOfPlayer", "getTeam", "getTeamOf"};
        for (String name : methodNames) {
            try {
                final var m = arena.getClass().getMethod(name, Player.class);
                return m.invoke(arena, p);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private void openKickSelect(Player player, Arena arena) {
        final FileConfiguration c = plugin.getAddonConfig();
        final String title = c.getString("ui.gui.kick-title", "&8Vote Kick");
        final Inventory inv = Bukkit.createInventory(new VoteMenuHolder(MenuType.KICK_SELECT, arena.getName()), 54, TextUtil.colorize(title));

        int slot = 0;
        for (Player p : arena.getPlayers()) {
            if (p.getUniqueId().equals(player.getUniqueId())) continue;
            if (slot >= inv.getSize() - 9) break;

            inv.setItem(slot++, playerHead(p, "&cKick &f" + p.getName(), List.of("&7Start a kick vote.", "", "&eClick")));
        }

        // Back button
        inv.setItem(53, item(Material.ARROW, "&7Back", List.of("&eClick to go back")));
        player.openInventory(inv);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        final InventoryHolder holder = e.getInventory().getHolder();
        if (!(holder instanceof VoteMenuHolder h)) return;

        e.setCancelled(true);

        final Arena arena = GameAPI.get().getArenaByExactName(h.arenaName);
        if (arena == null) {
            player.closeInventory();
            return;
        }

        final int slot = e.getRawSlot();
        if (slot < 0 || slot >= e.getInventory().getSize()) return;

        if (h.type == MenuType.MAIN) {
            if (slot == 11) {
                voteManager.requestStartVote(player, arena);
                player.closeInventory();
                return;
            }
            if (slot == 13) {
                voteManager.castVote(player, true);
                player.closeInventory();
                return;
            }
            if (slot == 15) {
                voteManager.castVote(player, false);
                player.closeInventory();
                return;
            }
            if (slot == 22) {
                if (voteManager.hasActiveVote(arena)) {
                    player.closeInventory();
                    return;
                }
                openKickSelect(player, arena);
                return;
            }
        } else if (h.type == MenuType.KICK_SELECT) {
            if (slot == 53) {
                openMain(player, arena);
                return;
            }

            final ItemStack clicked = e.getCurrentItem();
            if (clicked == null || clicked.getType() != Material.PLAYER_HEAD) return;

            final SkullMeta sm = (SkullMeta) clicked.getItemMeta();
            if (sm == null || sm.getOwningPlayer() == null) return;

            final Player target = sm.getOwningPlayer().getPlayer();
            if (target == null) return;

            voteManager.requestKickVote(player, arena, target);
            player.closeInventory();
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent e) {
        // nothing for now
    }

    private static ItemStack item(Material mat, String name, List<String> lore) {
        final ItemStack is = new ItemStack(mat);
        final ItemMeta meta = is.getItemMeta();
        meta.displayName(TextUtil.colorize(name));
        if (lore != null && !lore.isEmpty()) {
            final List<net.kyori.adventure.text.Component> l = new ArrayList<>();
            for (String s : lore) l.add(TextUtil.colorize(s));
            meta.lore(l);
        }
        is.setItemMeta(meta);
        return is;
    }

    private static ItemStack playerHead(Player player, String name, List<String> lore) {
        final ItemStack is = new ItemStack(Material.PLAYER_HEAD);
        final SkullMeta meta = (SkullMeta) is.getItemMeta();
        meta.setOwningPlayer(player);
        meta.displayName(TextUtil.colorize(name));
        if (lore != null && !lore.isEmpty()) {
            final List<net.kyori.adventure.text.Component> l = new ArrayList<>();
            for (String s : lore) l.add(TextUtil.colorize(s));
            meta.lore(l);
        }
        is.setItemMeta(meta);
        return is;
    }

        private enum MenuType { MAIN, KICK_SELECT }

    private static final class VoteMenuHolder implements InventoryHolder {
        private final MenuType type;
        private final String arenaName;

        private VoteMenuHolder(MenuType type, String arenaName) {
            this.type = type;
            this.arenaName = arenaName;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
