package com.rootchronicles.statistics.controller;

import com.rootchronicles.common.pagination.PageResponse;
import com.rootchronicles.statistics.dto.PlayerStatistics.Profile;
import com.rootchronicles.statistics.dto.PlayerStatistics.Summary;
import com.rootchronicles.statistics.service.PlayerStatisticsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/players")
public class PlayerQueryController {
    private final PlayerStatisticsService players;

    public PlayerQueryController(PlayerStatisticsService players) {
        this.players = players;
    }

    @GetMapping
    public PageResponse<Summary> list(@RequestParam(defaultValue = "") String q,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "20") int size,
                                      @RequestParam(defaultValue = "wins,desc") String sort) {
        return players.list(q, page, size, sort);
    }

    @GetMapping("/{id}")
    public Profile profile(@PathVariable long id,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                           @RequestParam(required = false) Long mapId) {
        return players.profile(id, from, to, mapId);
    }
}
