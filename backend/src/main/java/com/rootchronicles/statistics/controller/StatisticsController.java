package com.rootchronicles.statistics.controller;

import com.rootchronicles.statistics.dto.StatisticsFilter;
import com.rootchronicles.statistics.dto.StatisticsResponse;
import com.rootchronicles.statistics.service.StatisticsService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
public class StatisticsController {
    private final StatisticsService statistics;

    public StatisticsController(StatisticsService statistics) {
        this.statistics = statistics;
    }

    @GetMapping("/api/v1/statistics")
    public StatisticsResponse statistics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long mapId, @RequestParam(required = false) Long factionId) {
        return statistics.statistics(new StatisticsFilter(from, to, mapId, factionId));
    }
}
