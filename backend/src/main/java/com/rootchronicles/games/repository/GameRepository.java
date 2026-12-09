package com.rootchronicles.games.repository;

import com.rootchronicles.games.entity.Game;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

public interface GameRepository extends JpaRepository<Game, Long> {
    @EntityGraph(attributePaths = {"map", "createdBy", "updatedBy", "voidedBy", "participants",
            "participants.player", "participants.faction"})
    Optional<Game> findDetailsById(Long id);

    @EntityGraph(attributePaths = "map")
    @Query("select game from Game game where :includeVoided = true or game.status = COMPLETED")
    Page<Game> findHistory(boolean includeVoided, Pageable pageable);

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
