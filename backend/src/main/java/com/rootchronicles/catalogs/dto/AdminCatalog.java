package com.rootchronicles.catalogs.dto;

import java.util.List;

public record AdminCatalog(List<FactionItem> factions, List<MapItem> maps) {
    public record FactionItem(long id, String code, String name, String colorHex,
                              int maxCopiesPerGame, boolean active) {
    }

    public record MapItem(long id, String code, String name, boolean active) {
    }

    public record CreateFaction(String code, String name, String colorHex, Integer maxCopiesPerGame) {
    }

    public record UpdateFaction(String name, String colorHex, Integer maxCopiesPerGame, Boolean active) {
    }

    public record CreateMap(String code, String name) {
    }

    public record UpdateMap(String name, Boolean active) {
    }
}
