package com.rootchronicles.catalogs.service;

import com.rootchronicles.catalogs.dto.CatalogResponse;
import com.rootchronicles.catalogs.dto.CatalogResponse.FactionItem;
import com.rootchronicles.catalogs.dto.CatalogResponse.MapItem;
import com.rootchronicles.catalogs.repository.FactionRepository;
import com.rootchronicles.catalogs.repository.GameMapRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {
    private final FactionRepository factions;
    private final GameMapRepository maps;

    public CatalogService(FactionRepository factions, GameMapRepository maps) {
        this.factions = factions;
        this.maps = maps;
    }

    @Transactional(readOnly = true)
    public CatalogResponse findActiveCatalogs() {
        var factionItems = factions.findByActiveTrueOrderByNameAscIdAsc().stream()
                .map(faction -> new FactionItem(faction.getId(), faction.getCode(), faction.getName(),
                        faction.getColorHex(), faction.getMaxCopiesPerGame()))
                .toList();
        var mapItems = maps.findByActiveTrueOrderByNameAscIdAsc().stream()
                .map(map -> new MapItem(map.getId(), map.getCode(), map.getName()))
                .toList();
        return new CatalogResponse(factionItems, mapItems);
    }
}
