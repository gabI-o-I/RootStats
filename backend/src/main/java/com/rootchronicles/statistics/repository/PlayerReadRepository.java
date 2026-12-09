package com.rootchronicles.statistics.repository;

import com.rootchronicles.games.dto.GameView.FactionRef;
import com.rootchronicles.statistics.dto.PlayerStatistics.FactionStats;
import com.rootchronicles.statistics.dto.PlayerStatistics.Summary;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class PlayerReadRepository {
    private static final String PUBLIC_VISIBILITY = """
            (player.active OR EXISTS (
                SELECT 1 FROM game_participants participant
                JOIN games game ON game.id = participant.game_id
                WHERE participant.player_id = player.id AND game.status = 'COMPLETED'
            ))
            """;

    private static final String VISIBLE_PLAYERS = """
            SELECT player.id, player.display_name, player.active
            FROM players player
            WHERE (:search = '' OR strpos(lower(player.display_name), lower(:search)) > 0)
              AND
            """ + PUBLIC_VISIBILITY;

    private static final String ELIGIBLE_PROFILE = """
            WITH eligible AS (
                SELECT participant.faction_id, participant.victory_method, participant.final_score, participant.score_status
                FROM game_participants participant
                JOIN games game ON game.id = participant.game_id
                WHERE participant.player_id = :playerId AND game.status = 'COMPLETED'
                  AND (CAST(:fromDate AS DATE) IS NULL OR game.played_on >= CAST(:fromDate AS DATE))
                  AND (CAST(:toDate AS DATE) IS NULL OR game.played_on <= CAST(:toDate AS DATE))
                  AND (CAST(:mapId AS BIGINT) IS NULL OR game.map_id = CAST(:mapId AS BIGINT))
            )
            """;

    public enum PlayerSort {
        WINS("wins DESC, player.id ASC"),
        GAMES("games DESC, player.id ASC"),
        WIN_RATE("ranked.total_wins::numeric / NULLIF(ranked.total_games, 0) DESC NULLS LAST, player.id ASC"),
        DISPLAY_NAME("player.display_name ASC, player.id ASC");

        private final String sql;

        PlayerSort(String sql) {
            this.sql = sql;
        }
    }

    private final NamedParameterJdbcTemplate jdbc;

    public PlayerReadRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long count(String search) {
        return jdbc.queryForObject("SELECT count(*) FROM (" + VISIBLE_PLAYERS + ") visible",
                Map.of("search", search), Long.class);
    }

    public List<Summary> list(String search, PlayerSort sort, Pageable pageable) {
        var params = new MapSqlParameterSource("search", search)
                .addValue("limit", pageable.getPageSize())
                .addValue("offset", pageable.getOffset());
        String sql = "WITH visible_players AS (" + VISIBLE_PLAYERS + """
                ), faction_totals AS (
                    SELECT participant.player_id, participant.faction_id, count(*) AS games,
                           count(*) FILTER (WHERE participant.victory_method IS NOT NULL) AS wins
                    FROM visible_players player
                    JOIN game_participants participant ON participant.player_id = player.id
                    JOIN games game ON game.id = participant.game_id AND game.status = 'COMPLETED'
                    GROUP BY participant.player_id, participant.faction_id
                ), ranked AS (
                    SELECT totals.player_id, faction.id AS faction_id, faction.name, faction.color_hex,
                           sum(totals.games) OVER (PARTITION BY totals.player_id) AS total_games,
                           sum(totals.wins) OVER (PARTITION BY totals.player_id) AS total_wins,
                           row_number() OVER (PARTITION BY totals.player_id
                               ORDER BY totals.games DESC, faction.name ASC, faction.id ASC) AS position
                    FROM faction_totals totals JOIN factions faction ON faction.id = totals.faction_id
                )
                SELECT player.id, player.display_name, player.active, coalesce(ranked.total_games, 0) AS games,
                       coalesce(ranked.total_wins, 0) AS wins,
                       round(100.0 * ranked.total_wins / NULLIF(ranked.total_games, 0), 2) AS win_rate,
                       ranked.faction_id, ranked.name AS faction_name, ranked.color_hex AS faction_color
                FROM visible_players player
                LEFT JOIN ranked ON ranked.player_id = player.id AND ranked.position = 1
                ORDER BY
                """ + sort.sql + " LIMIT :limit OFFSET :offset";
        return jdbc.query(sql, params, (row, index) -> {
            Long factionId = row.getObject("faction_id", Long.class);
            FactionRef faction = factionId == null ? null
                    : new FactionRef(factionId, row.getString("faction_name"), row.getString("faction_color"));
            return new Summary(row.getLong("id"), row.getString("display_name"), row.getBoolean("active"),
                    row.getLong("games"), row.getLong("wins"), row.getBigDecimal("win_rate"), faction);
        });
    }

    public Optional<Identity> findVisible(long id) {
        return jdbc.query("""
                        SELECT player.id, player.display_name, player.active FROM players player
                        WHERE player.id = :playerId AND
                        """ + PUBLIC_VISIBILITY, Map.of("playerId", id),
                (row, index) -> new Identity(row.getLong("id"), row.getString("display_name"), row.getBoolean("active")))
                .stream().findFirst();
    }

    public Totals totals(long playerId, LocalDate from, LocalDate to, Long mapId) {
        return jdbc.queryForObject(ELIGIBLE_PROFILE + """
                SELECT count(*) AS games, count(*) FILTER (WHERE victory_method IS NOT NULL) AS wins,
                       round(100.0 * count(*) FILTER (WHERE victory_method IS NOT NULL) / nullif(count(*), 0), 2) AS win_rate,
                       round(avg(final_score) FILTER (WHERE score_status = 'TRACKED'), 2) AS average_score,
                       count(*) FILTER (WHERE score_status = 'TRACKED') AS scored_games
                FROM eligible
                """, profileParameters(playerId, from, to, mapId), (row, index) -> new Totals(
                        row.getLong("games"), row.getLong("wins"), row.getBigDecimal("win_rate"),
                        row.getBigDecimal("average_score"), row.getLong("scored_games")));
    }

    public List<FactionStats> factions(long playerId, LocalDate from, LocalDate to, Long mapId) {
        return jdbc.query(ELIGIBLE_PROFILE + """
                , grouped AS (
                    SELECT faction_id, count(*) AS games, count(*) FILTER (WHERE victory_method IS NOT NULL) AS wins
                    FROM eligible GROUP BY faction_id
                )
                SELECT faction.id, faction.name, faction.color_hex, grouped.games, grouped.wins,
                       round(100.0 * grouped.games / sum(grouped.games) OVER (), 2) AS use_rate,
                       round(100.0 * grouped.wins / grouped.games, 2) AS win_rate
                FROM grouped JOIN factions faction ON faction.id = grouped.faction_id
                ORDER BY grouped.games DESC, faction.name ASC, faction.id ASC
                """, profileParameters(playerId, from, to, mapId), (row, index) -> new FactionStats(
                        new FactionRef(row.getLong("id"), row.getString("name"), row.getString("color_hex")),
                        row.getLong("games"), row.getLong("wins"), row.getBigDecimal("use_rate"), row.getBigDecimal("win_rate")));
    }

    private static MapSqlParameterSource profileParameters(long playerId, LocalDate from, LocalDate to, Long mapId) {
        return new MapSqlParameterSource("playerId", playerId)
                .addValue("fromDate", from).addValue("toDate", to).addValue("mapId", mapId);
    }

    public record Identity(long id, String displayName, boolean active) {
    }

    public record Totals(long games, long wins, BigDecimal winRate, BigDecimal averageScore, long scoredGames) {
    }
}
