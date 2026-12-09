package com.rootchronicles.games.repository;

import com.rootchronicles.games.entity.GameParticipant;
import com.rootchronicles.games.entity.GameParticipantId;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface GameParticipantRepository extends JpaRepository<GameParticipant, GameParticipantId> {
    @EntityGraph(attributePaths = {"player", "faction"})
    List<GameParticipant> findByGameIdIn(Collection<Long> gameIds);
}
