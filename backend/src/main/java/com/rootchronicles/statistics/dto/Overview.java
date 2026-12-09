package com.rootchronicles.statistics.dto;

import java.math.BigDecimal;

public record Overview(long games, long uniquePlayers, long usedFactions, long totalMinutes, long timedGames,
                       BigDecimal averageDuration, BigDecimal averageWinningScore, long scoredWinners,
                       BigDecimal averagePlayers) {
}
