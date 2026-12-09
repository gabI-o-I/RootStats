package com.rootchronicles.statistics.dto;

import com.rootchronicles.games.dto.GameView.Summary;

import java.util.List;

public record HomeResponse(Overview overview, List<Summary> latestGames) {
}
