package com.rootchronicles.audit.entity;

import com.fasterxml.jackson.databind.JsonNode;
import com.rootchronicles.games.entity.Game;
import com.rootchronicles.security.entity.AdminUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "game_audit_events")
public class GameAuditEvent {
    public enum EventType { CREATED, UPDATED, VOIDED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id", nullable = false)
    private AdminUser actor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EventType eventType;

    @Column(nullable = false)
    private Instant occurredAt;

    @JdbcTypeCode(SqlTypes.JSON)
    private JsonNode beforeState;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private JsonNode afterState;

    @Column(length = 500)
    private String reason;

    protected GameAuditEvent() {
    }

    public GameAuditEvent(Game game, AdminUser actor, EventType eventType, Instant occurredAt,
                          JsonNode beforeState, JsonNode afterState, String reason) {
        this.game = game;
        this.actor = actor;
        this.eventType = eventType;
        this.occurredAt = occurredAt;
        this.beforeState = beforeState;
        this.afterState = afterState;
        this.reason = reason;
    }

    public Long getId() {
        return id;
    }

    public AdminUser getActor() {
        return actor;
    }

    public EventType getEventType() {
        return eventType;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public JsonNode getBeforeState() {
        return beforeState;
    }

    public JsonNode getAfterState() {
        return afterState;
    }

    public String getReason() {
        return reason;
    }
}
