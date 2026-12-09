package com.rootchronicles.statistics.repository;

import com.rootchronicles.statistics.dto.Overview;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class OverviewRepository {
    private final JdbcTemplate jdbc;

    public OverviewRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Overview overview() {
        return jdbc.queryForObject("""
                WITH eligible_games AS (
                    SELECT id, duration_minutes
                    FROM games
                    WHERE status = 'COMPLETED'
                ), game_totals AS (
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
                """, (row, index) -> new Overview(row.getLong("games"), row.getLong("unique_players"),
                        row.getLong("used_factions"), row.getLong("total_minutes"), row.getLong("timed_games"),
                        row.getBigDecimal("average_duration"), row.getBigDecimal("average_winning_score"),
                        row.getLong("scored_winners"), row.getBigDecimal("average_players")));
    }
}
