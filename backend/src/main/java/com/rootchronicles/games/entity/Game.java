package com.rootchronicles.games.entity;

import com.rootchronicles.catalogs.entity.GameMap;
import com.rootchronicles.security.entity.AdminUser;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "games")
public class Game {
    public enum SetupType { STANDARD, ADVANCED, CUSTOM }
    public enum Status { COMPLETED, VOIDED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate playedOn;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "map_id", nullable = false)
    private GameMap map;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SetupType setupType;

    private Integer durationMinutes;

    @Column(columnDefinition = "text")
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Version
    @Column(nullable = false)
    private Long version;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false, updatable = false)
    private AdminUser createdBy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "updated_by", nullable = false)
    private AdminUser updatedBy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    private Instant voidedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "voided_by")
    private AdminUser voidedBy;

    @Column(length = 500)
    private String voidReason;

    @OneToMany(mappedBy = "game", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<GameParticipant> participants = new ArrayList<>();

    protected Game() {
    }

    public Game(AdminUser actor, Instant now) {
        status = Status.COMPLETED;
        createdBy = actor;
        createdAt = now;
    }

    public void update(LocalDate date, GameMap gameMap, SetupType setup,
                       Integer minutes, String adminNotes, AdminUser actor, Instant now) {
        playedOn = date;
        map = gameMap;
        setupType = setup;
        durationMinutes = minutes;
        notes = adminNotes;
        updatedBy = actor;
        updatedAt = now;
    }

    public void voidGame(AdminUser actor, String reason, Instant now) {
        status = Status.VOIDED;
        voidedBy = actor;
        voidedAt = now;
        voidReason = reason;
        updatedBy = actor;
        updatedAt = now;
    }

    public void retainParticipants(Set<Long> playerIds) {
        participants.removeIf(participant -> !playerIds.contains(participant.getPlayer().getId()));
    }

    public void addParticipant(GameParticipant participant) {
        participants.add(participant);
    }

    public List<GameParticipant> getParticipants() {
        return List.copyOf(participants);
    }

    public Long getId() {
        return id;
    }

    public LocalDate getPlayedOn() {
        return playedOn;
    }

    public GameMap getMap() {
        return map;
    }

    public SetupType getSetupType() {
        return setupType;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public String getNotes() {
        return notes;
    }

    public Status getStatus() {
        return status;
    }

    public Long getVersion() {
        return version;
    }

    public AdminUser getCreatedBy() {
        return createdBy;
    }

    public AdminUser getUpdatedBy() {
        return updatedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getVoidedAt() {
        return voidedAt;
    }

    public AdminUser getVoidedBy() {
        return voidedBy;
    }

    public String getVoidReason() {
        return voidReason;
    }
}
