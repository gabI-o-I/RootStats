package com.rootchronicles.games.repository;

import com.rootchronicles.games.entity.GameParticipant;
import com.rootchronicles.games.entity.GameParticipantId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameParticipantRepository extends JpaRepository<GameParticipant, GameParticipantId> {
}
