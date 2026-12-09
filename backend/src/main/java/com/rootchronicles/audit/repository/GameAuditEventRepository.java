package com.rootchronicles.audit.repository;

import com.rootchronicles.audit.entity.GameAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameAuditEventRepository extends JpaRepository<GameAuditEvent, Long> {
}
