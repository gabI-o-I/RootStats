package com.rootchronicles.statistics.service;

import com.rootchronicles.common.error.DomainException;
import com.rootchronicles.common.error.DomainException.Code;
import com.rootchronicles.common.pagination.PageResponse;
import com.rootchronicles.common.pagination.PaginationPolicy;
import com.rootchronicles.statistics.dto.PlayerStatistics.Profile;
import com.rootchronicles.statistics.dto.PlayerStatistics.Summary;
import com.rootchronicles.statistics.repository.PlayerReadRepository;
import com.rootchronicles.statistics.repository.PlayerReadRepository.PlayerSort;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static com.rootchronicles.common.catalog.CatalogWriteSupport.requireId;
import static com.rootchronicles.common.filter.FilterValidation.validateDateRange;
import static com.rootchronicles.common.filter.FilterValidation.validatePositiveId;

@Service
public class PlayerStatisticsService {
    private final PlayerReadRepository players;

    public PlayerStatisticsService(PlayerReadRepository players) {
        this.players = players;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<Summary> list(String q, int page, int size, String sort) {
        var search = q.strip();
        if (search.indexOf('\0') >= 0 || search.codePointCount(0, search.length()) > 80) {
            throw new DomainException(Code.INVALID_FILTER, "q", "Busca con un alias de hasta 80 caracteres.");
        }
        var order = switch (sort) {
            case "wins,desc" -> PlayerSort.WINS;
            case "games,desc" -> PlayerSort.GAMES;
            case "winRate,desc" -> PlayerSort.WIN_RATE;
            case "displayName,asc" -> PlayerSort.DISPLAY_NAME;
            default -> throw new DomainException(Code.INVALID_FILTER, "sort", "Selecciona un orden de jugadores válido.");
        };
        var pageable = PaginationPolicy.pageRequest(page, size, Sort.unsorted());
        var rows = players.list(search, order, pageable);
        return PageResponse.from(new PageImpl<>(rows, pageable, players.count(search)));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Profile profile(long id, LocalDate from, LocalDate to, Long mapId) {
        requireId(id);
        validateDateRange(from, to);
        validatePositiveId(mapId, "mapId");
        var player = players.findVisible(id).orElseThrow(() ->
                new DomainException(Code.PLAYER_NOT_FOUND, "id", "No existe el jugador."));
        var totals = players.totals(id, from, to, mapId);
        var factions = players.factions(id, from, to, mapId);
        return new Profile(player.id(), player.displayName(), player.active(), totals.games(), totals.wins(),
                totals.winRate(), totals.averageScore(), totals.scoredGames(),
                factions.isEmpty() ? null : factions.getFirst().faction(), factions);
    }
}
