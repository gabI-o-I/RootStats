package com.rootchronicles.games.repository;

import com.rootchronicles.catalogs.entity.Faction;
import com.rootchronicles.games.entity.GameParticipant;
import com.rootchronicles.games.entity.GameParticipantId;
import com.rootchronicles.players.entity.Player;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public interface GameParticipantRepository extends JpaRepository<GameParticipant, GameParticipantId> {
    @EntityGraph(attributePaths = {"player", "faction"})
    List<GameParticipant> findByGameIdIn(Collection<Long> gameIds);

    default Map<Long, List<GameParticipant>> findGroupedByGame(List<Long> gameIds) {
        if (gameIds.isEmpty()) {
            return Map.of();
        }
        return findByGameIdIn(gameIds).stream()
                .collect(Collectors.groupingBy(participant -> participant.getGame().getId()));
    }

    @Query("""
            select distinct player from GameParticipant participant join participant.player player
            where participant.game.status = COMPLETED order by player.displayName, player.id
            """)
    List<Player> findPublicPlayers();

    @Query("""
            select distinct faction from GameParticipant participant join participant.faction faction
            where participant.game.status = COMPLETED order by faction.name, faction.id
            """)
    List<Faction> findPublicFactions();
}
