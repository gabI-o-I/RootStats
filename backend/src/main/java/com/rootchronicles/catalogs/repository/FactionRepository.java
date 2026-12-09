package com.rootchronicles.catalogs.repository;

import com.rootchronicles.catalogs.entity.Faction;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

public interface FactionRepository extends JpaRepository<Faction, Long> {
    List<Faction> findByActiveTrueOrderByNameAscIdAsc();

    List<Faction> findAllByOrderByNameAscIdAsc();

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select faction from Faction faction where faction.id in :ids")
    List<Faction> findForGame(Set<Long> ids);
}
