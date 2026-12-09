package com.rootchronicles.games.dto;

import com.rootchronicles.games.entity.Game.SetupType;
import com.rootchronicles.games.entity.Game.Status;
import com.rootchronicles.games.entity.GameParticipant.ScoreStatus;
import com.rootchronicles.games.entity.GameParticipant.VictoryMethod;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record AdminGame(long id, LocalDate playedOn, MapRef map, SetupType setupType, Integer durationMinutes,
                        String notes, Status status, long version, List<Participant> participants,
                        Instant createdAt, String createdBy, Instant updatedAt, String updatedBy,
                        Instant voidedAt, String voidedBy, String voidReason, List<Warning> warnings) {
    public record MapRef(long id, String name) {
    }

    public record PlayerRef(long id, String displayName) {
    }

    public record FactionRef(long id, String name, String colorHex) {
    }

    public record Participant(PlayerRef player, FactionRef faction, Short seatOrder, ScoreStatus scoreStatus,
                              Integer finalScore, VictoryMethod victoryMethod, Long coalitionPartnerPlayerId) {
    }

    public record Winner(PlayerRef player, FactionRef faction, VictoryMethod victoryMethod, Integer finalScore) {
    }

    public record Summary(long id, LocalDate playedOn, MapRef map, int participantCount,
                          Integer durationMinutes, Status status, List<Winner> winners) {
    }

    public record Warning(String code, String message) {
    }
}
