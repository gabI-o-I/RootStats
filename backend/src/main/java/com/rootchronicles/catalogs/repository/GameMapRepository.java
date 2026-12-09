package com.rootchronicles.catalogs.repository;

import com.rootchronicles.catalogs.entity.GameMap;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GameMapRepository extends JpaRepository<GameMap, Long> {
    List<GameMap> findByActiveTrueOrderByNameAscIdAsc();

    List<GameMap> findAllByOrderByNameAscIdAsc();
}
