package com.rootchronicles.games.controller;

import com.rootchronicles.common.pagination.PageResponse;
import com.rootchronicles.games.dto.GameView.Detail;
import com.rootchronicles.games.dto.GameView.Filters;
import com.rootchronicles.games.dto.GameView.Summary;
import com.rootchronicles.games.service.PublicGameService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/games")
public class PublicGameController {
    private final PublicGameService games;

    public PublicGameController(PublicGameService games) {
        this.games = games;
    }

    @GetMapping
    public PageResponse<Summary> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long mapId, @RequestParam(required = false) Long playerId,
            @RequestParam(required = false) Long factionId, @RequestParam(defaultValue = "playedOn,desc") String sort) {
        return games.list(page, size, from, to, mapId, playerId, factionId, sort);
    }

    @GetMapping("/{id}")
    public Detail detail(@PathVariable long id) {
        return games.detail(id);
    }

    @GetMapping("/filters")
    public Filters filters() {
        return games.filters();
    }
}
