package com.rootchronicles.games.service;

import com.rootchronicles.common.error.DomainException;
import com.rootchronicles.common.error.DomainException.Code;
import com.rootchronicles.common.pagination.PageResponse;
import com.rootchronicles.common.pagination.PaginationPolicy;
import com.rootchronicles.games.dto.GameView.Detail;
import com.rootchronicles.games.dto.GameView.Filters;
import com.rootchronicles.games.dto.GameView.Summary;
import com.rootchronicles.games.entity.Game;
import com.rootchronicles.games.entity.Game.Status;
import com.rootchronicles.games.entity.GameParticipant;
import com.rootchronicles.games.repository.GameParticipantRepository;
import com.rootchronicles.games.repository.GameRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static com.rootchronicles.common.catalog.CatalogWriteSupport.requireId;

@Service
public class PublicGameService {
    private final GameRepository games;
    private final GameParticipantRepository participants;

    public PublicGameService(GameRepository games, GameParticipantRepository participants) {
        this.games = games;
        this.participants = participants;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<Summary> list(int page, int size, LocalDate from, LocalDate to,
                                      Long mapId, Long playerId, Long factionId, String sort) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new DomainException(Code.INVALID_FILTER, "to", "La fecha final debe ser igual o posterior a la inicial.");
        }
        validateId(mapId, "mapId");
        validateId(playerId, "playerId");
        validateId(factionId, "factionId");
        var direction = switch (sort) {
            case "playedOn,desc" -> Sort.Direction.DESC;
            case "playedOn,asc" -> Sort.Direction.ASC;
            default -> throw new DomainException(Code.INVALID_FILTER, "sort", "Selecciona un orden de fecha válido.");
        };

        var pageable = PaginationPolicy.pageRequest(page, size, Sort.by(direction, "playedOn", "id"));
        var result = games.findPublicHistory(from, to, mapId, playerId, factionId, pageable);
        var byGame = participants.findGroupedByGame(result.stream().map(Game::getId).toList());
        return PageResponse.from(result.map(game -> summary(game, byGame.getOrDefault(game.getId(), List.of()))));
    }

    @Transactional(readOnly = true)
    public Detail detail(long id) {
        var game = games.findByIdAndStatus(requireId(id), Status.COMPLETED).orElseThrow(() ->
                new DomainException(Code.GAME_NOT_FOUND, "id", "No existe la partida."));
        return new Detail(game.getId(), game.getPlayedOn(), GameViewMapper.map(game.getMap()), game.getSetupType(),
                game.getDurationMinutes(), GameViewMapper.participants(game.getParticipants()));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<Summary> latest() {
        var latest = games.findTop5ByStatusOrderByPlayedOnDescIdDesc(Status.COMPLETED);
        var byGame = participants.findGroupedByGame(latest.stream().map(Game::getId).toList());
        return latest.stream().map(game -> summary(game, byGame.getOrDefault(game.getId(), List.of()))).toList();
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Filters filters() {
        return new Filters(games.findPublicMaps().stream().map(GameViewMapper::map).toList(),
                participants.findPublicPlayers().stream().map(GameViewMapper::player).toList(),
                participants.findPublicFactions().stream().map(GameViewMapper::faction).toList());
    }

    private static Summary summary(Game game, List<GameParticipant> rows) {
        return new Summary(game.getId(), game.getPlayedOn(), GameViewMapper.map(game.getMap()), rows.size(),
                game.getDurationMinutes(), GameViewMapper.winners(rows));
    }

    private static void validateId(Long id, String field) {
        if (id != null && id <= 0) {
            throw new DomainException(Code.INVALID_FILTER, field, "Selecciona un identificador positivo.");
        }
    }
}
