package com.rootchronicles.games.entity;

import com.rootchronicles.catalogs.entity.Faction;
import com.rootchronicles.players.entity.Player;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

@Entity
@Table(name = "game_participants")
public class GameParticipant {
    public enum ScoreStatus { TRACKED, NOT_TRACKED, UNKNOWN }
    public enum VictoryMethod { POINTS, DOMINANCE, COALITION }

    @EmbeddedId
    private GameParticipantId id;

    @MapsId("gameId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @MapsId("playerId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "faction_id", nullable = false)
    private Faction faction;

    private Short seatOrder;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ScoreStatus scoreStatus;

    private Integer finalScore;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private VictoryMethod victoryMethod;

    private Long coalitionPartnerPlayerId;

    protected GameParticipant() {
    }

    public GameParticipant(Game game, Player player) {
        this.game = game;
        this.player = player;
        this.id = new GameParticipantId(game.getId(), player.getId());
    }

    public void update(Faction faction, Short seatOrder, ScoreStatus scoreStatus, Integer finalScore,
                       VictoryMethod victoryMethod, Long coalitionPartnerPlayerId) {
        this.faction = faction;
        this.seatOrder = seatOrder;
        this.scoreStatus = scoreStatus;
        this.finalScore = finalScore;
        this.victoryMethod = victoryMethod;
        this.coalitionPartnerPlayerId = coalitionPartnerPlayerId;
    }

    public Game getGame() {
        return game;
    }

    public Player getPlayer() {
        return player;
    }

    public Faction getFaction() {
        return faction;
    }

    public Short getSeatOrder() {
        return seatOrder;
    }

    public ScoreStatus getScoreStatus() {
        return scoreStatus;
    }

    public Integer getFinalScore() {
        return finalScore;
    }

    public VictoryMethod getVictoryMethod() {
        return victoryMethod;
    }

    public Long getCoalitionPartnerPlayerId() {
        return coalitionPartnerPlayerId;
    }
}
