package com.rootchronicles.catalogs.controller;

import com.rootchronicles.catalogs.dto.AdminCatalog;
import com.rootchronicles.catalogs.service.CatalogAdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/admin/catalogs")
public class AdminCatalogController {
    private final CatalogAdminService catalogs;

    public AdminCatalogController(CatalogAdminService catalogs) {
        this.catalogs = catalogs;
    }

    @GetMapping
    public AdminCatalog list() {
        return catalogs.listCatalogs();
    }

    @PostMapping("/factions")
    public ResponseEntity<AdminCatalog.FactionItem> createFaction(@RequestBody AdminCatalog.CreateFaction input) {
        var faction = catalogs.createFaction(input);
        return ResponseEntity.created(URI.create("/api/v1/admin/catalogs/factions/" + faction.id())).body(faction);
    }

    @PutMapping("/factions/{id}")
    public AdminCatalog.FactionItem updateFaction(@PathVariable long id, @RequestBody AdminCatalog.UpdateFaction input) {
        return catalogs.updateFaction(id, input);
    }

    @PostMapping("/maps")
    public ResponseEntity<AdminCatalog.MapItem> createMap(@RequestBody AdminCatalog.CreateMap input) {
        var map = catalogs.createMap(input);
        return ResponseEntity.created(URI.create("/api/v1/admin/catalogs/maps/" + map.id())).body(map);
    }

    @PutMapping("/maps/{id}")
    public AdminCatalog.MapItem updateMap(@PathVariable long id, @RequestBody AdminCatalog.UpdateMap input) {
        return catalogs.updateMap(id, input);
    }
}
