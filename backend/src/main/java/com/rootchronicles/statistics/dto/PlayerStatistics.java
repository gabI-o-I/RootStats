package com.rootchronicles.statistics.dto;

import com.rootchronicles.games.dto.GameView.FactionRef;

import java.math.BigDecimal;
import java.util.List;

public final class PlayerStatistics {
    private PlayerStatistics() {
    }

    public record Summary(long id, String displayName, boolean active, long games, long wins,
                          BigDecimal winRate, FactionRef mostPlayedFaction) {
    }

    public record Profile(long id, String displayName, boolean active, long games, long wins,
                          BigDecimal winRate, BigDecimal averageScore, long scoredGames,
                          FactionRef mostPlayedFaction, List<FactionStats> factionStats) {
    }

    public record FactionStats(FactionRef faction, long games, long wins, BigDecimal useRate, BigDecimal winRate) {
    }
}
