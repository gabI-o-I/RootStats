package com.rootchronicles.statistics;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@EnabledIfEnvironmentVariable(named = "ROOTSTATS_DB_TESTS", matches = "true")
@Transactional
class GlobalStatisticsTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void combinesFiltersAndCountsTwoVagabondParticipationsInOneGame() throws Exception {
        long map = map("M7_STATS");
        long otherMap = map("M7_OTHER");
        long admin = jdbc.queryForObject("""
                INSERT INTO admin_users (username, password_hash) VALUES ('m7_fixture', 'fixture') RETURNING id
                """, Long.class);
        long first = player("M7 Alicia");
        long second = player("M7 Bruno");
        long third = player("M7 Carmen");
        long vagabond = faction("VAGABOND");
        long eyrie = faction("EYRIE");
        long marquise = faction("MARQUISE");

        long january = game(admin, map, "2024-01-01", 90);
        participant(january, first, vagabond, 1, 32, "POINTS");
        participant(january, second, vagabond, 2, 0, null);
        participant(january, third, eyrie, 3, 13, null);
        long march = game(admin, map, "2024-03-31", null);
        participant(march, first, eyrie, 1, 31, "POINTS");
        participant(march, second, marquise, 2, 19, null);
        long voided = game(admin, map, "2024-02-14", 120);
        participant(voided, first, vagabond, 1, 40, "POINTS");
        participant(voided, second, marquise, 2, 17, null);
        jdbc.update("""
                UPDATE games SET status = 'VOIDED', voided_by = ?, voided_at = CURRENT_TIMESTAMP,
                    void_reason = 'M7 fixture' WHERE id = ?
                """, admin, voided);

        long excludedMap = game(admin, otherMap, "2024-02-01", 120);
        participant(excludedMap, first, vagabond, 1, 35, "POINTS");
        participant(excludedMap, second, marquise, 2, 12, null);
        long excludedDate = game(admin, map, "2024-04-01", 120);
        participant(excludedDate, first, vagabond, 1, 35, "POINTS");
        participant(excludedDate, second, marquise, 2, 12, null);
        jdbc.execute("SET CONSTRAINTS ALL IMMEDIATE");

        mvc.perform(get("/api/v1/statistics")
                        .param("from", "2024-01-01").param("to", "2024-03-31").param("mapId", String.valueOf(map)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.games").value(2))
                .andExpect(jsonPath("$.overview.uniquePlayers").value(3))
                .andExpect(jsonPath("$.overview.usedFactions").value(3))
                .andExpect(jsonPath("$.overview.totalMinutes").value(90))
                .andExpect(jsonPath("$.overview.timedGames").value(1))
                .andExpect(jsonPath("$.overview.averageDuration").value(90))
                .andExpect(jsonPath("$.overview.averageWinningScore").value(31.5))
                .andExpect(jsonPath("$.overview.scoredWinners").value(2))
                .andExpect(jsonPath("$.overview.averagePlayers").value(2.5))
                .andExpect(jsonPath("$.factionStats.length()").value(3))
                .andExpect(jsonPath("$.monthlyActivity.length()").value(3))
                .andExpect(jsonPath("$.monthlyActivity[0].month").value("2024-01"))
                .andExpect(jsonPath("$.monthlyActivity[0].games").value(1))
                .andExpect(jsonPath("$.monthlyActivity[1].month").value("2024-02"))
                .andExpect(jsonPath("$.monthlyActivity[1].games").value(0))
                .andExpect(jsonPath("$.monthlyActivity[2].month").value("2024-03"))
                .andExpect(jsonPath("$.monthlyActivity[2].games").value(1));

        mvc.perform(get("/api/v1/statistics")
                        .param("from", "2024-01-01").param("to", "2024-03-31")
                        .param("mapId", String.valueOf(map)).param("factionId", String.valueOf(vagabond)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.games").value(1))
                .andExpect(jsonPath("$.overview.averagePlayers").value(3))
                .andExpect(jsonPath("$.overview.usedFactions").value(2))
                .andExpect(jsonPath("$.factionStats.length()").value(1))
                .andExpect(jsonPath("$.factionStats[0].faction.id").value(vagabond))
                .andExpect(jsonPath("$.factionStats[0].games").value(2))
                .andExpect(jsonPath("$.factionStats[0].wins").value(1))
                .andExpect(jsonPath("$.factionStats[0].winRate").value(50))
                .andExpect(jsonPath("$.monthlyActivity[0].games").value(1))
                .andExpect(jsonPath("$.monthlyActivity[2].games").value(0));

        mvc.perform(get("/api/v1/statistics").param("mapId", String.valueOf(map)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyActivity.length()").value(4))
                .andExpect(jsonPath("$.monthlyActivity[3].month").value("2024-04"));
    }

    @Test
    void fillsEmptyExplicitRangesAndKeepsAveragesUndefinedWithoutSamples() throws Exception {
        mvc.perform(get("/api/v1/statistics").param("mapId", String.valueOf(map("M7_EMPTY")))
                        .param("from", "2024-01-01").param("to", "2024-02-29"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.games").value(0))
                .andExpect(jsonPath("$.overview.averagePlayers").value(nullValue()))
                .andExpect(jsonPath("$.overview.averageDuration").value(nullValue()))
                .andExpect(jsonPath("$.overview.averageWinningScore").value(nullValue()))
                .andExpect(jsonPath("$.factionStats").isEmpty())
                .andExpect(jsonPath("$.monthlyActivity.length()").value(2))
                .andExpect(jsonPath("$.monthlyActivity[1].games").value(0));
    }

    @Test
    void validatesDatesAndFilterIds() throws Exception {
        mvc.perform(get("/api/v1/statistics").param("from", "2024-02-01").param("to", "2024-01-01"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("to"));
        mvc.perform(get("/api/v1/statistics").param("from", "2014-01-01").param("to", "2024-01-01"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("to"));
        mvc.perform(get("/api/v1/statistics").param("mapId", "0"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("mapId"));
        mvc.perform(get("/api/v1/statistics").param("factionId", "-1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("factionId"));
    }

    private long map(String code) {
        return jdbc.queryForObject("INSERT INTO game_maps (code, name) VALUES (?, ?) RETURNING id",
                Long.class, code, code);
    }

    private long faction(String code) {
        return jdbc.queryForObject("SELECT id FROM factions WHERE code = ?", Long.class, code);
    }

    private long player(String name) {
        return jdbc.queryForObject("INSERT INTO players (display_name) VALUES (?) RETURNING id", Long.class, name);
    }

    private long game(long admin, long map, String date, Integer duration) {
        return jdbc.queryForObject("""
                INSERT INTO games (played_on, map_id, duration_minutes, setup_type, created_by, updated_by)
                VALUES (?, ?, ?, 'STANDARD', ?, ?) RETURNING id
                """, Long.class, LocalDate.parse(date), map, duration, admin, admin);
    }

    private void participant(long game, long player, long faction, int seat, int score, String victory) {
        jdbc.update("""
                INSERT INTO game_participants (game_id, player_id, faction_id, seat_order, score_status,
                                               final_score, victory_method)
                VALUES (?, ?, ?, ?, 'TRACKED', ?, ?)
                """, game, player, faction, seat, score, victory);
    }
}
