package com.rootchronicles.catalogs.service;

import com.rootchronicles.catalogs.dto.AdminCatalog;
import com.rootchronicles.catalogs.dto.AdminCatalog.CreateFaction;
import com.rootchronicles.catalogs.dto.AdminCatalog.CreateMap;
import com.rootchronicles.catalogs.dto.AdminCatalog.FactionItem;
import com.rootchronicles.catalogs.dto.AdminCatalog.MapItem;
import com.rootchronicles.catalogs.dto.AdminCatalog.UpdateFaction;
import com.rootchronicles.catalogs.dto.AdminCatalog.UpdateMap;
import com.rootchronicles.catalogs.entity.Faction;
import com.rootchronicles.catalogs.entity.GameMap;
import com.rootchronicles.catalogs.repository.FactionRepository;
import com.rootchronicles.catalogs.repository.GameMapRepository;
import com.rootchronicles.common.error.DomainException;
import com.rootchronicles.common.error.DomainException.Code;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.regex.Pattern;

import static com.rootchronicles.common.catalog.CatalogWriteSupport.requireActive;
import static com.rootchronicles.common.catalog.CatalogWriteSupport.requireId;
import static com.rootchronicles.common.catalog.CatalogWriteSupport.requireName;
import static com.rootchronicles.common.catalog.CatalogWriteSupport.saveWithUniqueCheck;

@Service
@PreAuthorize("hasRole('ADMIN')")
public class CatalogAdminService {
    private static final int MAX_NAME_LENGTH = 100;
    private static final Pattern CODE_PATTERN = Pattern.compile("[A-Z][A-Z0-9_]{0,39}");
    private static final Pattern COLOR_PATTERN = Pattern.compile("#[0-9A-Fa-f]{6}");

    private final FactionRepository factions;
    private final GameMapRepository maps;

    public CatalogAdminService(FactionRepository factions, GameMapRepository maps) {
        this.factions = factions;
        this.maps = maps;
    }

    @Transactional(readOnly = true)
    public AdminCatalog listCatalogs() {
        return new AdminCatalog(
                factions.findAllByOrderByNameAscIdAsc().stream().map(CatalogAdminService::toFactionItem).toList(),
                maps.findAllByOrderByNameAscIdAsc().stream().map(CatalogAdminService::toMapItem).toList());
    }

    @Transactional
    public FactionItem createFaction(CreateFaction input) {
        var faction = new Faction(requireCode(input.code()), requireName(input.name(), MAX_NAME_LENGTH, "name"),
                requireColor(input.colorHex()), requireCopyLimit(input.maxCopiesPerGame()), Instant.now());
        return toFactionItem(saveWithUniqueCheck(() -> factions.saveAndFlush(faction)));
    }

    @Transactional
    public FactionItem updateFaction(long id, UpdateFaction input) {
        var faction = factions.findById(requireId(id)).orElseThrow(() ->
                new DomainException(Code.CATALOG_ITEM_NOT_FOUND, "id", "No existe la facción."));
        faction.update(requireName(input.name(), MAX_NAME_LENGTH, "name"), requireColor(input.colorHex()),
                requireCopyLimit(input.maxCopiesPerGame()), requireActive(input.active()), Instant.now());
        return toFactionItem(saveWithUniqueCheck(() -> factions.saveAndFlush(faction)));
    }

    @Transactional
    public MapItem createMap(CreateMap input) {
        var map = new GameMap(requireCode(input.code()), requireName(input.name(), MAX_NAME_LENGTH, "name"), Instant.now());
        return toMapItem(saveWithUniqueCheck(() -> maps.saveAndFlush(map)));
    }

    @Transactional
    public MapItem updateMap(long id, UpdateMap input) {
        var map = maps.findById(requireId(id)).orElseThrow(() ->
                new DomainException(Code.CATALOG_ITEM_NOT_FOUND, "id", "No existe el mapa."));
        map.update(requireName(input.name(), MAX_NAME_LENGTH, "name"), requireActive(input.active()), Instant.now());
        return toMapItem(saveWithUniqueCheck(() -> maps.saveAndFlush(map)));
    }

    private static FactionItem toFactionItem(Faction faction) {
        return new FactionItem(faction.getId(), faction.getCode(), faction.getName(),
                faction.getColorHex(), faction.getMaxCopiesPerGame(), faction.isActive());
    }

    private static MapItem toMapItem(GameMap map) {
        return new MapItem(map.getId(), map.getCode(), map.getName(), map.isActive());
    }

    private static String requireCode(String code) {
        if (code == null || !CODE_PATTERN.matcher(code).matches()) {
            throw new DomainException(Code.INVALID_INPUT, "code",
                    "Usa hasta 40 caracteres: empieza con una letra mayúscula y continúa con mayúsculas, dígitos o guiones bajos.");
        }
        return code;
    }

    private static String requireColor(String color) {
        if (color == null || !COLOR_PATTERN.matcher(color).matches()) {
            throw new DomainException(Code.INVALID_INPUT, "colorHex", "Usa un color hexadecimal con formato #RRGGBB.");
        }
        return color;
    }

    private static short requireCopyLimit(Integer limit) {
        if (limit == null || limit < 1 || limit > 6) {
            throw new DomainException(Code.INVALID_INPUT, "maxCopiesPerGame", "Indica entre 1 y 6 copias por partida.");
        }
        return limit.shortValue();
    }
}
