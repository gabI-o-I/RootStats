package com.rootchronicles.games.dto;

import com.rootchronicles.games.dto.GameView.MapRef;
import com.rootchronicles.games.dto.GameView.Participant;
import com.rootchronicles.games.dto.GameView.Winner;
import com.rootchronicles.games.entity.Game.SetupType;
import com.rootchronicles.games.entity.Game.Status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record AdminGame(long id, LocalDate playedOn, MapRef map, SetupType setupType, Integer durationMinutes,
                        String notes, Status status, long version, List<Participant> participants,
                        Instant createdAt, String createdBy, Instant updatedAt, String updatedBy,
                        Instant voidedAt, String voidedBy, String voidReason, List<Warning> warnings) {
    public record Summary(long id, LocalDate playedOn, MapRef map, int participantCount,
                          Integer durationMinutes, Status status, List<Winner> winners) {
    }

    public record Warning(String code, String message) {
    }
}
