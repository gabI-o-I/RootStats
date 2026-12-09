package com.rootchronicles.players.repository;

import com.rootchronicles.players.entity.Player;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

public interface PlayerRepository extends JpaRepository<Player, Long> {
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select player from Player player where player.id in :ids")
    List<Player> findForGame(Set<Long> ids);
}
