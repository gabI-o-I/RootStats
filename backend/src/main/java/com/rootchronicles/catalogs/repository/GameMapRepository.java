package com.rootchronicles.catalogs.repository;

import com.rootchronicles.catalogs.entity.GameMap;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface GameMapRepository extends JpaRepository<GameMap, Long> {
    List<GameMap> findByActiveTrueOrderByNameAscIdAsc();

    List<GameMap> findAllByOrderByNameAscIdAsc();

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select gameMap from GameMap gameMap where gameMap.id = :id")
    Optional<GameMap> findForGame(long id);
}
