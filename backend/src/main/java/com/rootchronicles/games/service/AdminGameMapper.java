package com.rootchronicles.games.service;

import com.rootchronicles.games.dto.AdminGame;
import com.rootchronicles.games.dto.AdminGame.Summary;
import com.rootchronicles.games.dto.AdminGame.Warning;
import com.rootchronicles.games.entity.Game;
import com.rootchronicles.games.entity.GameParticipant;

import java.util.List;

final class AdminGameMapper {
    private AdminGameMapper() {
    }

    static AdminGame detail(Game game, List<Warning> warnings) {
        return new AdminGame(game.getId(), game.getPlayedOn(), GameViewMapper.map(game.getMap()), game.getSetupType(),
                game.getDurationMinutes(), game.getNotes(), game.getStatus(), game.getVersion(),
                GameViewMapper.participants(game.getParticipants()), game.getCreatedAt(), game.getCreatedBy().getUsername(),
                game.getUpdatedAt(), game.getUpdatedBy().getUsername(), game.getVoidedAt(),
                game.getVoidedBy() == null ? null : game.getVoidedBy().getUsername(), game.getVoidReason(), warnings);
    }

    static Summary summary(Game game, List<GameParticipant> participants) {
        return new Summary(game.getId(), game.getPlayedOn(), GameViewMapper.map(game.getMap()), participants.size(),
                game.getDurationMinutes(), game.getStatus(), GameViewMapper.winners(participants));
    }
}
