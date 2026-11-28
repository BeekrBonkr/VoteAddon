package com.beekrbonkr.mbedwarsvote;

import de.marcely.bedwars.api.arena.Arena;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class VoteSession {

    public enum Type {
        START_MATCH,
        KICK_PLAYER
    }

    private final Arena arena;
    private final Type type;
    private final UUID initiator;
    private final UUID kickTarget; // null unless KICK_PLAYER
    private final int totalPlayersAtStart;
    private final int requiredYes;
    private int secondsRemaining;

    private final Map<UUID, Boolean> votes = new HashMap<>();

    // Chat status throttling: when the counts changed but the last chat line is too recent,
    // the session is marked dirty and the next tick sends one combined update.
    private long lastStatusBroadcastMillis;
    private boolean statusDirty;

    VoteSession(Arena arena, Type type, UUID initiator, UUID kickTarget, int totalPlayersAtStart, int requiredYes, int secondsRemaining) {
        this.arena = arena;
        this.type = type;
        this.initiator = initiator;
        this.kickTarget = kickTarget;
        this.totalPlayersAtStart = totalPlayersAtStart;
        this.requiredYes = requiredYes;
        this.secondsRemaining = secondsRemaining;
    }

    public Arena getArena() {
        return arena;
    }

    public Type getType() {
        return type;
    }

    public UUID getInitiator() {
        return initiator;
    }

    public UUID getKickTarget() {
        return kickTarget;
    }

    public int getTotalPlayersAtStart() {
        return totalPlayersAtStart;
    }

    public int getRequiredYes() {
        return requiredYes;
    }

    public int getSecondsRemaining() {
        return secondsRemaining;
    }

    public void decrementSeconds() {
        secondsRemaining = Math.max(0, secondsRemaining - 1);
    }

    /** Records a vote. Returns false if the player had already cast this exact vote. */
    public boolean setVote(UUID voter, boolean yes) {
        final Boolean previous = votes.put(voter, yes);
        return previous == null || previous != yes;
    }

    public long getLastStatusBroadcastMillis() {
        return lastStatusBroadcastMillis;
    }

    public void markStatusBroadcast(long nowMillis) {
        lastStatusBroadcastMillis = nowMillis;
        statusDirty = false;
    }

    public boolean isStatusDirty() {
        return statusDirty;
    }

    public void markStatusDirty() {
        statusDirty = true;
    }

    public Boolean getVote(UUID voter) {
        return votes.get(voter);
    }

    public int getYesCount() {
        int yes = 0;
        for (Boolean v : votes.values()) {
            if (Boolean.TRUE.equals(v)) yes++;
        }
        return yes;
    }

    public int getNoCount() {
        int no = 0;
        for (Boolean v : votes.values()) {
            if (Boolean.FALSE.equals(v)) no++;
        }
        return no;
    }
}
