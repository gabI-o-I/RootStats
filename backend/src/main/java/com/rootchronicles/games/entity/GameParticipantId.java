package com.rootchronicles.games.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class GameParticipantId implements Serializable {
    @Column(name = "game_id")
    private Long gameId;

    @Column(name = "player_id")
    private Long playerId;

    protected GameParticipantId() {
    }

    public GameParticipantId(Long gameId, Long playerId) {
        this.gameId = gameId;
        this.playerId = playerId;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof GameParticipantId id
                && Objects.equals(gameId, id.gameId)
                && Objects.equals(playerId, id.playerId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(gameId, playerId);
    }
}
