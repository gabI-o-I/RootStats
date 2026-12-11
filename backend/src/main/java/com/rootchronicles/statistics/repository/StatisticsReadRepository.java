package com.rootchronicles.statistics.repository;

import com.rootchronicles.games.dto.GameView.FactionRef;
import com.rootchronicles.statistics.dto.Overview;
import com.rootchronicles.statistics.dto.StatisticsResponse.FactionStats;
import com.rootchronicles.statistics.dto.StatisticsResponse.MonthlyActivity;
import com.rootchronicles.statistics.dto.StatisticsFilter;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Repository
public class StatisticsReadRepository {
    private static final String ELIGIBLE = """
            WITH eligible_games AS (
                SELECT game.id, game.played_on, game.duration_minutes
                FROM games game
                WHERE game.status = 'COMPLETED'
                  AND (CAST(:fromDate AS DATE) IS NULL OR game.played_on >= CAST(:fromDate AS DATE))
                  AND (CAST(:toDate AS DATE) IS NULL OR game.played_on <= CAST(:toDate AS DATE))
                  AND (CAST(:mapId AS BIGINT) IS NULL OR game.map_id = CAST(:mapId AS BIGINT))
                  AND (CAST(:factionId AS BIGINT) IS NULL OR EXISTS (
                      SELECT 1 FROM game_participants entry
                      WHERE entry.game_id = game.id AND entry.faction_id = :factionId
                  ))
            )
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public StatisticsReadRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Overview overview(StatisticsFilter filter) {
        return jdbc.queryForObject(ELIGIBLE + """
                , game_totals AS (
                    SELECT count(*) AS games,
                           coalesce(sum(duration_minutes), 0) AS total_minutes,
                           count(duration_minutes) AS timed_games,
                           round(avg(duration_minutes), 2) AS average_duration
                    FROM eligible_games
                ), participant_totals AS (
                    SELECT count(*) AS participations,
                           count(DISTINCT participant.player_id) AS unique_players,
                           count(DISTINCT participant.faction_id) AS used_factions,
                           round(avg(participant.final_score) FILTER (WHERE participant.victory_method IS NOT NULL
                               AND participant.score_status = 'TRACKED'), 2) AS average_winning_score,
                           count(*) FILTER (WHERE participant.victory_method IS NOT NULL
                               AND participant.score_status = 'TRACKED') AS scored_winners
                    FROM game_participants participant
                    JOIN eligible_games game ON game.id = participant.game_id
                )
                SELECT game_totals.*, participant_totals.*,
                       round(participations::numeric / nullif(games, 0), 2) AS average_players
                FROM game_totals CROSS JOIN participant_totals
                """, parameters(filter), (row, index) -> new Overview(row.getLong("games"), row.getLong("unique_players"),
                        row.getLong("used_factions"), row.getLong("total_minutes"), row.getLong("timed_games"),
                        row.getBigDecimal("average_duration"), row.getBigDecimal("average_winning_score"),
                        row.getLong("scored_winners"), row.getBigDecimal("average_players")));
    }

    public List<FactionStats> factions(StatisticsFilter filter) {
        return jdbc.query(ELIGIBLE + """
                SELECT faction.id, faction.name, faction.color_hex, count(*) AS games,
                       count(*) FILTER (WHERE participant.victory_method IS NOT NULL) AS wins,
                       round(100.0 * count(*) FILTER (WHERE participant.victory_method IS NOT NULL)
                             / count(*), 2) AS win_rate
                FROM eligible_games game
                JOIN game_participants participant ON participant.game_id = game.id
                JOIN factions faction ON faction.id = participant.faction_id
                WHERE CAST(:factionId AS BIGINT) IS NULL OR faction.id = :factionId
                GROUP BY faction.id, faction.name, faction.color_hex
                ORDER BY win_rate DESC, faction.name, faction.id
                """, parameters(filter), (row, index) -> new FactionStats(
                        new FactionRef(row.getLong("id"), row.getString("name"), row.getString("color_hex")),
                        row.getLong("games"), row.getLong("wins"), row.getBigDecimal("win_rate")));
    }

    public List<MonthlyActivity> activeMonths(StatisticsFilter filter) {
        return jdbc.query(ELIGIBLE + """
                SELECT date_trunc('month', played_on)::date AS month, count(*) AS games
                FROM eligible_games
                GROUP BY month
                ORDER BY month
                """, parameters(filter), (row, index) ->
                new MonthlyActivity(YearMonth.from(row.getObject("month", LocalDate.class)), row.getLong("games")));
    }

    private static MapSqlParameterSource parameters(StatisticsFilter filter) {
        return new MapSqlParameterSource()
                .addValue("fromDate", filter.from()).addValue("toDate", filter.to())
                .addValue("mapId", filter.mapId()).addValue("factionId", filter.factionId());
    }
}
