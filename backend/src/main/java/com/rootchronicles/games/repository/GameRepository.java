package com.rootchronicles.games.repository;

import com.rootchronicles.games.entity.Game;
import com.rootchronicles.games.entity.Game.Status;
import com.rootchronicles.catalogs.entity.GameMap;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface GameRepository extends JpaRepository<Game, Long> {
    @EntityGraph(attributePaths = {"map", "createdBy", "updatedBy", "voidedBy", "participants",
            "participants.player", "participants.faction"})
    Optional<Game> findDetailsById(Long id);

    @EntityGraph(attributePaths = "map")
    @Query("select game from Game game where :includeVoided = true or game.status = COMPLETED")
    Page<Game> findHistory(boolean includeVoided, Pageable pageable);

    @EntityGraph(attributePaths = {"map", "participants", "participants.player", "participants.faction"})
    Optional<Game> findByIdAndStatus(long id, Status status);

    @EntityGraph(attributePaths = "map")
    List<Game> findTop5ByStatusOrderByPlayedOnDescIdDesc(Status status);

    @EntityGraph(attributePaths = "map")
    @Query("""
            select game from Game game
            where game.status = COMPLETED
              and (cast(:fromDate as date) is null or game.playedOn >= :fromDate)
              and (cast(:toDate as date) is null or game.playedOn <= :toDate)
              and (cast(:mapId as long) is null or game.map.id = :mapId)
              and (cast(:playerId as long) is null or exists (
                  select 1 from GameParticipant playerRow
                  where playerRow.game = game and playerRow.player.id = :playerId
              ))
              and (cast(:factionId as long) is null or exists (
                  select 1 from GameParticipant factionRow
                  where factionRow.game = game and factionRow.faction.id = :factionId
              ))
            """)
    Page<Game> findPublicHistory(LocalDate fromDate, LocalDate toDate, Long mapId, Long playerId,
                                 Long factionId, Pageable pageable);

    @Query("""
            select distinct gameMap from Game game join game.map gameMap
            where game.status = COMPLETED order by gameMap.name, gameMap.id
            """)
    List<GameMap> findPublicMaps();

    @Query(value = """
            SELECT EXISTS (
                SELECT game.id
                FROM games game JOIN game_participants participant ON participant.game_id = game.id
                WHERE game.id <> :id AND game.status = 'COMPLETED' AND game.played_on = :playedOn
                    AND game.map_id = :mapId
                GROUP BY game.id
                HAVING count(*) = :participantCount
                    AND count(*) FILTER (WHERE participant.player_id IN (:playerIds)) = :participantCount
            )
            """, nativeQuery = true)
    boolean hasDuplicate(long id, LocalDate playedOn, long mapId, Set<Long> playerIds, int participantCount);
}
