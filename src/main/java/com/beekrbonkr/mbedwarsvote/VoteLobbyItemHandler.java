package com.beekrbonkr.mbedwarsvote;

import de.marcely.bedwars.api.arena.Arena;
import de.marcely.bedwars.api.game.lobby.LobbyItem;
import de.marcely.bedwars.api.game.lobby.LobbyItemHandler;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class VoteLobbyItemHandler extends LobbyItemHandler {

    private final VoteMenu voteMenu;

    public VoteLobbyItemHandler(Plugin plugin, String id, VoteMenu voteMenu) {
        super(id, plugin);
        this.voteMenu = voteMenu;
    }

    @Override
    public void handleUse(Player player, Arena arena, LobbyItem item) {
        // Only makes sense in lobby
        if (arena == null) {
            return;
        }
        this.voteMenu.openMain(player, arena);
    }

    @Override
    public boolean isVisible(Player player, Arena arena, LobbyItem item) {
        // If the item exists in lobby-hotbar.yml it will only show in lobby anyway,
        // but we keep this conservative.
        return arena != null && arena.getStatus().isLobby();
    }
}
