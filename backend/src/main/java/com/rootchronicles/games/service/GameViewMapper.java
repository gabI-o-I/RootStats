package com.rootchronicles.games.service;

import com.rootchronicles.catalogs.entity.Faction;
import com.rootchronicles.catalogs.entity.GameMap;
import com.rootchronicles.games.dto.GameView.FactionRef;
import com.rootchronicles.games.dto.GameView.MapRef;
import com.rootchronicles.games.dto.GameView.Participant;
import com.rootchronicles.games.dto.GameView.PlayerRef;
import com.rootchronicles.games.dto.GameView.Winner;
import com.rootchronicles.games.entity.GameParticipant;
import com.rootchronicles.players.entity.Player;

import java.util.Comparator;
import java.util.List;

final class GameViewMapper {
    private static final Comparator<GameParticipant> PARTICIPANT_ORDER = Comparator
            .comparing(GameParticipant::getSeatOrder, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(participant -> participant.getPlayer().getId());

    private GameViewMapper() {
    }

    static List<Participant> participants(List<GameParticipant> participants) {
        return participants.stream().sorted(PARTICIPANT_ORDER)
                .map(participant -> new Participant(player(participant.getPlayer()), faction(participant.getFaction()),
                        participant.getSeatOrder(), participant.getScoreStatus(), participant.getFinalScore(),
                        participant.getVictoryMethod(), participant.getCoalitionPartnerPlayerId()))
                .toList();
    }

    static List<Winner> winners(List<GameParticipant> participants) {
        return participants.stream()
                .filter(participant -> participant.getVictoryMethod() != null)
                .sorted(PARTICIPANT_ORDER)
                .map(participant -> new Winner(player(participant.getPlayer()), faction(participant.getFaction()),
                        participant.getVictoryMethod(), participant.getFinalScore()))
                .toList();
    }

    static MapRef map(GameMap map) {
        return new MapRef(map.getId(), map.getName());
    }

    static PlayerRef player(Player player) {
        return new PlayerRef(player.getId(), player.getDisplayName());
    }

    static FactionRef faction(Faction faction) {
        return new FactionRef(faction.getId(), faction.getName(), faction.getColorHex());
    }
}
