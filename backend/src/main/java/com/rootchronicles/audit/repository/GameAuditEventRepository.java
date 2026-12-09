package com.rootchronicles.audit.repository;

import com.rootchronicles.audit.entity.GameAuditEvent;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GameAuditEventRepository extends JpaRepository<GameAuditEvent, Long> {
    @EntityGraph(attributePaths = "actor")
    List<GameAuditEvent> findByGameIdOrderByOccurredAtDescIdDesc(long gameId);
}
