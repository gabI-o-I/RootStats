package com.rootchronicles.games.service;

import com.rootchronicles.games.dto.AdminGame;
import com.rootchronicles.games.dto.AdminGame.FactionRef;
import com.rootchronicles.games.dto.AdminGame.MapRef;
import com.rootchronicles.games.dto.AdminGame.Participant;
import com.rootchronicles.games.dto.AdminGame.PlayerRef;
import com.rootchronicles.games.dto.AdminGame.Summary;
import com.rootchronicles.games.dto.AdminGame.Warning;
import com.rootchronicles.games.dto.AdminGame.Winner;
import com.rootchronicles.games.entity.Game;
import com.rootchronicles.games.entity.GameParticipant;

import java.util.Comparator;
import java.util.List;

final class AdminGameMapper {
    private static final Comparator<GameParticipant> PARTICIPANT_ORDER = Comparator
            .comparing(GameParticipant::getSeatOrder, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(participant -> participant.getPlayer().getId());

    private AdminGameMapper() {
    }

    static AdminGame detail(Game game, List<Warning> warnings) {
        var participants = game.getParticipants().stream().sorted(PARTICIPANT_ORDER)
                .map(participant -> new Participant(player(participant), faction(participant), participant.getSeatOrder(),
                        participant.getScoreStatus(), participant.getFinalScore(), participant.getVictoryMethod(),
                        participant.getCoalitionPartnerPlayerId()))
                .toList();

        return new AdminGame(game.getId(), game.getPlayedOn(), map(game), game.getSetupType(),
                game.getDurationMinutes(), game.getNotes(), game.getStatus(), game.getVersion(), participants,
                game.getCreatedAt(), game.getCreatedBy().getUsername(), game.getUpdatedAt(), game.getUpdatedBy().getUsername(),
                game.getVoidedAt(), game.getVoidedBy() == null ? null : game.getVoidedBy().getUsername(),
                game.getVoidReason(), warnings);
    }

    static Summary summary(Game game, List<GameParticipant> participants) {
        var winners = participants.stream()
                .filter(participant -> participant.getVictoryMethod() != null)
                .sorted(PARTICIPANT_ORDER)
                .map(participant -> new Winner(player(participant), faction(participant),
                        participant.getVictoryMethod(), participant.getFinalScore()))
                .toList();
        return new Summary(game.getId(), game.getPlayedOn(), map(game), participants.size(),
                game.getDurationMinutes(), game.getStatus(), winners);
    }

    private static MapRef map(Game game) {
        return new MapRef(game.getMap().getId(), game.getMap().getName());
    }

    private static PlayerRef player(GameParticipant participant) {
        var player = participant.getPlayer();
        return new PlayerRef(player.getId(), player.getDisplayName());
    }

    private static FactionRef faction(GameParticipant participant) {
        var faction = participant.getFaction();
        return new FactionRef(faction.getId(), faction.getName(), faction.getColorHex());
    }
}
