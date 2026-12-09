package com.rootchronicles.games.service;

import com.rootchronicles.catalogs.entity.Faction;
import com.rootchronicles.catalogs.entity.GameMap;
import com.rootchronicles.catalogs.repository.FactionRepository;
import com.rootchronicles.catalogs.repository.GameMapRepository;
import com.rootchronicles.common.error.ApiProblem.FieldError;
import com.rootchronicles.common.error.DomainException;
import com.rootchronicles.games.dto.GameInput;
import com.rootchronicles.games.dto.GameInput.Participant;
import com.rootchronicles.games.entity.Game;
import com.rootchronicles.games.entity.Game.SetupType;
import com.rootchronicles.games.entity.GameParticipant.ScoreStatus;
import com.rootchronicles.games.entity.GameParticipant.VictoryMethod;
import com.rootchronicles.players.entity.Player;
import com.rootchronicles.players.repository.PlayerRepository;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
class GameValidator {
    private final GameMapRepository maps;
    private final PlayerRepository players;
    private final FactionRepository factions;
    private final Clock clock;

    GameValidator(GameMapRepository maps, PlayerRepository players, FactionRepository factions, Clock clock) {
        this.maps = maps;
        this.players = players;
        this.factions = factions;
        this.clock = clock;
    }

    ResolvedGame validate(GameInput input, Game existing) {
        var errors = new Errors();
        validateFields(input, errors);
        errors.verify();

        var participants = input.participants();
        var byPlayer = participants.stream().collect(Collectors.toMap(Participant::playerId, Function.identity()));
        var factionIds = participants.stream().map(Participant::factionId).collect(Collectors.toSet());
        var historicalFactions = existing == null ? Map.<Long, Long>of() : existing.getParticipants().stream()
                .collect(Collectors.toMap(p -> p.getPlayer().getId(), p -> p.getFaction().getId()));
        var map = maps.findForGame(input.mapId()).orElse(null);
        var playerRefs = players.findForGame(byPlayer.keySet()).stream()
                .collect(Collectors.toMap(Player::getId, Function.identity()));
        var factionRefs = factions.findForGame(factionIds).stream()
                .collect(Collectors.toMap(Faction::getId, Function.identity()));

        if (map == null) {
            errors.add("mapId", "CATALOG_ITEM_NOT_FOUND", "El mapa seleccionado no existe.");
        } else if (!map.isActive() && (existing == null || !map.getId().equals(existing.getMap().getId()))) {
            errors.add("mapId", "CATALOG_ITEM_INACTIVE", "Selecciona un mapa activo.");
        }

        var factionCopies = new HashMap<Long, Integer>();
        var usedAllies = new HashSet<Long>();
        var resolved = new ArrayList<ResolvedParticipant>();
        for (int index = 0; index < participants.size(); index++) {
            var participant = participants.get(index);
            var path = participantPath(index);
            var player = playerRefs.get(participant.playerId());
            var faction = factionRefs.get(participant.factionId());
            Long historicalFaction = historicalFactions.get(participant.playerId());

            if (player == null) {
                errors.add(path + "playerId", "PLAYER_NOT_FOUND", "El jugador seleccionado no existe.");
            } else if (!player.isActive() && historicalFaction == null) {
                errors.add(path + "playerId", "CATALOG_ITEM_INACTIVE", "Selecciona un jugador activo.");
            }
            if (faction == null) {
                errors.add(path + "factionId", "CATALOG_ITEM_NOT_FOUND", "La facción seleccionada no existe.");
            } else {
                if (!faction.isActive() && !faction.getId().equals(historicalFaction)) {
                    errors.add(path + "factionId", "CATALOG_ITEM_INACTIVE", "Selecciona una facción activa.");
                }
                if (factionCopies.merge(faction.getId(), 1, Integer::sum) > faction.getMaxCopiesPerGame()) {
                    errors.add(path + "factionId", "FACTION_COPY_LIMIT", "Se superó el máximo de copias de esta facción.");
                }
            }

            Long allyId = participant.coalitionPartnerPlayerId();
            if (allyId != null) {
                if (!usedAllies.add(allyId)) {
                    errors.add(path + "coalitionPartnerPlayerId", "INVALID_COALITION", "Ese jugador ya tiene una coalición.");
                }
                validateCoalition(participant, byPlayer.get(allyId), faction, participants.size(), path, errors);
            }
            resolved.add(new ResolvedParticipant(participant, player, faction));
        }
        errors.verify();
        return new ResolvedGame(map, List.copyOf(resolved));
    }

    private void validateFields(GameInput input, Errors errors) {
        if (input.playedOn() == null || input.playedOn().isAfter(LocalDate.now(clock))) {
            errors.add("playedOn", "INVALID_DATE", "Indica una fecha de juego que no sea futura.");
        }
        if (!positive(input.mapId())) {
            errors.add("mapId", "INVALID_MAP", "Selecciona un mapa.");
        }
        if (input.setupType() == null) {
            errors.add("setupType", "INVALID_SETUP", "Selecciona un tipo de preparación.");
        }
        if (input.durationMinutes() != null && input.durationMinutes() < 1) {
            errors.add("durationMinutes", "INVALID_DURATION", "Si conoces la duración, indica minutos positivos.");
        }
        String notes = input.notes();
        if (notes != null && (notes.indexOf('\0') >= 0 || notes.codePointCount(0, notes.length()) > 3000)) {
            errors.add("notes", "INVALID_NOTES", "Escribe notas válidas de hasta 3000 caracteres.");
        }

        var all = input.participants();
        if (all == null || all.size() < 2 || all.size() > 6) {
            errors.add("participants", "INVALID_PARTICIPANT_COUNT", "Registra entre dos y seis participantes.");
            return;
        }
        var playerIds = new HashSet<Long>();
        var seats = new HashSet<Integer>();
        int winners = 0;
        int pointsWinners = 0;
        for (int index = 0; index < all.size(); index++) {
            var participant = all.get(index);
            var path = participantPath(index);
            if (participant == null) {
                errors.add("participants[" + index + "]", "INVALID_PARTICIPANT", "Completa el participante.");
                continue;
            }

            if (!positive(participant.playerId())) {
                errors.add(path + "playerId", "INVALID_PLAYER", "Selecciona un jugador.");
            } else if (!playerIds.add(participant.playerId())) {
                errors.add(path + "playerId", "DUPLICATE_PLAYER", "Este jugador ya participa en la partida.");
            }
            if (!positive(participant.factionId())) {
                errors.add(path + "factionId", "INVALID_FACTION", "Selecciona una facción.");
            }
            Integer seat = participant.seatOrder();
            if (seat != null && (seat < 1 || seat > all.size() || !seats.add(seat))) {
                errors.add(path + "seatOrder", "INVALID_SEAT", "El asiento debe ser único y estar dentro del número de participantes.");
            }

            validateResult(participant, input.setupType(), path, errors);
            if (participant.victoryMethod() != null) winners++;
            if (participant.victoryMethod() == VictoryMethod.POINTS) pointsWinners++;
        }
        if (winners == 0) {
            errors.add("participants", "INVALID_WINNER", "Indica al menos un ganador.");
        }
        if (pointsWinners > 1 && !Boolean.TRUE.equals(input.simultaneousPointsConfirmed())) {
            errors.add("simultaneousPointsConfirmed", "CONFIRM_TIED_VICTORY",
                    "Confirma la victoria simultánea por puntos si las reglas de esta partida la permiten.");
        }
    }

    private static void validateResult(Participant participant, SetupType setup, String path, Errors errors) {
        ScoreStatus scoreStatus = participant.scoreStatus();
        Integer score = participant.finalScore();
        VictoryMethod victory = participant.victoryMethod();
        Long ally = participant.coalitionPartnerPlayerId();
        boolean tracked = scoreStatus == ScoreStatus.TRACKED;
        if (scoreStatus == null) {
            errors.add(path + "scoreStatus", "INVALID_SCORE", "Indica el estado de la puntuación.");
        } else if ((tracked && (score == null || score < 0)) || (!tracked && score != null)) {
            errors.add(path + "finalScore", "INVALID_SCORE",
                    "Si la puntuación está contabilizada debe ser un entero positivo o cero. En otro caso déjala vacía.");
        }
        if (victory == VictoryMethod.POINTS && (!tracked || score == null || score < 30)) {
            errors.add(path + "victoryMethod", "INVALID_WINNER", "Una victoria por puntos requiere al menos 30 PV contabilizados.");
        }
        if (victory == VictoryMethod.DOMINANCE && scoreStatus != ScoreStatus.NOT_TRACKED) {
            errors.add(path + "scoreStatus", "INVALID_SCORE", "En una victoria por dominación la puntuación no se contabiliza.");
        }
        if (setup == SetupType.STANDARD && victory == null && tracked && score != null && score >= 30) {
            errors.add(path + "finalScore", "INVALID_SCORE",
                    "En una partida estándar, un participante sin victoria no puede tener 30 PV o más.");
        }

        if (victory == VictoryMethod.COALITION && ally == null) {
            errors.add(path + "coalitionPartnerPlayerId", "INVALID_COALITION", "Selecciona al aliado de la coalición.");
        }
        if (ally != null && (!positive(ally) || Objects.equals(participant.playerId(), ally)
                || scoreStatus != ScoreStatus.NOT_TRACKED || (victory != null && victory != VictoryMethod.COALITION))) {
            errors.add(path + "coalitionPartnerPlayerId", "INVALID_COALITION",
                    "La coalición requiere un aliado distinto y una puntuación no contabilizada.");
        }
    }

    private static void validateCoalition(Participant participant, Participant ally, Faction faction,
                                          int count, String path, Errors errors) {
        if (faction == null || !"VAGABOND".equals(faction.getCode()) || count < 4) {
            errors.add(path + "coalitionPartnerPlayerId", "INVALID_COALITION",
                    "Solo el Vagabundo puede formar una coalición, en partidas con al menos cuatro jugadores.");
        }
        if (ally == null || ally.coalitionPartnerPlayerId() != null || ally.scoreStatus() == ScoreStatus.NOT_TRACKED
                || ally.victoryMethod() == VictoryMethod.DOMINANCE) {
            errors.add(path + "coalitionPartnerPlayerId", "INVALID_COALITION",
                    "El aliado debe participar en la partida sin dominación ni otra coalición.");
        } else if ((participant.victoryMethod() == VictoryMethod.COALITION) != (ally.victoryMethod() != null)) {
            errors.add(path + "victoryMethod", "INVALID_COALITION", "El Vagabundo comparte el resultado de su aliado.");
        }
    }

    private static String participantPath(int index) {
        return "participants[" + index + "].";
    }

    private static boolean positive(Long value) {
        return value != null && value > 0;
    }

    record ResolvedGame(GameMap map, List<ResolvedParticipant> participants) {
    }

    record ResolvedParticipant(Participant input, Player player, Faction faction) {
    }

    private static final class Errors {
        private final List<FieldError> items = new ArrayList<>();

        void add(String field, String code, String message) {
            items.add(new FieldError(field, code, message));
        }

        void verify() {
            if (!items.isEmpty()) {
                throw new DomainException(DomainException.Code.INVALID_GAME, "Corrige los datos de la partida.", items);
            }
        }
    }
}
