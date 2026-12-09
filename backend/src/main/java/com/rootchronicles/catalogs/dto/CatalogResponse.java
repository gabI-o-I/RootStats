package com.rootchronicles.catalogs.dto;

import java.util.List;

public record CatalogResponse(List<FactionItem> factions, List<MapItem> maps) {
    public record FactionItem(long id, String code, String name, String colorHex, int maxCopiesPerGame) {
    }

    public record MapItem(long id, String code, String name) {
    }
}
