package com.rootchronicles.catalogs.controller;

import com.rootchronicles.catalogs.dto.CatalogResponse;
import com.rootchronicles.catalogs.service.CatalogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/catalogs")
public class CatalogController {
    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public CatalogResponse getCatalogs() {
        return catalogService.findActiveCatalogs();
    }
}
