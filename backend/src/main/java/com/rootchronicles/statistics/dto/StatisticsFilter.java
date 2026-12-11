package com.rootchronicles.statistics.dto;

import java.time.LocalDate;

public record StatisticsFilter(LocalDate from, LocalDate to, Long mapId, Long factionId) {
    public static final StatisticsFilter ALL = new StatisticsFilter(null, null, null, null);
}
