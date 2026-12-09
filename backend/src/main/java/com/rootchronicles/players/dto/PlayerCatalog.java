package com.rootchronicles.players.dto;

public final class PlayerCatalog {
    private PlayerCatalog() {
    }

    public record Item(long id, String displayName, boolean active) {
    }

    public record Create(String displayName) {
    }

    public record Update(String displayName, Boolean active) {
    }
}
