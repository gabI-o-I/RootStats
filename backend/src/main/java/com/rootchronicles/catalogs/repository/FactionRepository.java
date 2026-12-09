package com.rootchronicles.catalogs.repository;

import com.rootchronicles.catalogs.entity.Faction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FactionRepository extends JpaRepository<Faction, Long> {
    List<Faction> findByActiveTrueOrderByNameAscIdAsc();

    List<Faction> findAllByOrderByNameAscIdAsc();
}
