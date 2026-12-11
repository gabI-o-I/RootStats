package com.rootchronicles.statistics.dto;

import com.rootchronicles.games.dto.GameView.FactionRef;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

public record StatisticsResponse(Overview overview, List<FactionStats> factionStats,
                                 List<MonthlyActivity> monthlyActivity) {
    public record FactionStats(FactionRef faction, long games, long wins, BigDecimal winRate) {
    }

    public record MonthlyActivity(YearMonth month, long games) {
    }
}
