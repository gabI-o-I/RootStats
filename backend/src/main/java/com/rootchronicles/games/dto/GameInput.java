package com.rootchronicles.games.dto;

import com.rootchronicles.games.entity.Game.SetupType;
import com.rootchronicles.games.entity.GameParticipant.ScoreStatus;
import com.rootchronicles.games.entity.GameParticipant.VictoryMethod;

import java.time.LocalDate;
import java.util.List;

public record GameInput(LocalDate playedOn, Long mapId, SetupType setupType, Integer durationMinutes,
                        String notes, List<Participant> participants, Boolean simultaneousPointsConfirmed,
                        Long version) {
    public record Participant(Long playerId, Long factionId, Integer seatOrder, ScoreStatus scoreStatus,
                              Integer finalScore, VictoryMethod victoryMethod, Long coalitionPartnerPlayerId) {
    }

    public record VoidRequest(Long version, String reason) {
    }
}
