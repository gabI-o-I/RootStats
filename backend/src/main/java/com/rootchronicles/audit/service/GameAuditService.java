package com.rootchronicles.audit.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rootchronicles.audit.entity.GameAuditEvent;
import com.rootchronicles.audit.entity.GameAuditEvent.EventType;
import com.rootchronicles.audit.repository.GameAuditEventRepository;
import com.rootchronicles.games.dto.AdminGame;
import com.rootchronicles.games.entity.Game;
import com.rootchronicles.security.entity.AdminUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class GameAuditService {
    private final GameAuditEventRepository events;
    private final ObjectMapper mapper;

    public GameAuditService(GameAuditEventRepository events, ObjectMapper mapper) {
        this.events = events;
        this.mapper = mapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Game game, AdminUser actor, EventType type, AdminGame before, AdminGame after, String reason) {
        JsonNode beforeState = before == null ? null : mapper.valueToTree(before);
        events.save(new GameAuditEvent(game, actor, type, game.getUpdatedAt(),
                beforeState, mapper.valueToTree(after), reason));
    }

    public List<AuditRecord> history(long gameId) {
        return events.findByGameIdOrderByOccurredAtDescIdDesc(gameId).stream()
                .map(event -> new AuditRecord(event.getId(), event.getActor().getUsername(), event.getEventType(),
                        event.getOccurredAt(), event.getBeforeState(), event.getAfterState(), event.getReason()))
                .toList();
    }

    public record AuditRecord(long id, String actor, EventType eventType, Instant occurredAt,
                              JsonNode beforeState, JsonNode afterState, String reason) {
    }
}
