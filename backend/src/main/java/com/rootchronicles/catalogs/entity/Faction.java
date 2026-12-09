package com.rootchronicles.catalogs.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "factions")
public class Faction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40, unique = true, updatable = false)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 7)
    private String colorHex;

    @Column(nullable = false)
    private short maxCopiesPerGame;

    @Column(nullable = false)
    private boolean active;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Faction() {
    }

    public Faction(String code, String name, String colorHex, short maxCopiesPerGame, Instant now) {
        this.code = code;
        this.createdAt = now;
        update(name, colorHex, maxCopiesPerGame, true, now);
    }

    public void update(String name, String colorHex, short maxCopiesPerGame, boolean active, Instant now) {
        this.name = name;
        this.colorHex = colorHex;
        this.maxCopiesPerGame = maxCopiesPerGame;
        this.active = active;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getColorHex() {
        return colorHex;
    }

    public short getMaxCopiesPerGame() {
        return maxCopiesPerGame;
    }

    public boolean isActive() {
        return active;
    }
}
