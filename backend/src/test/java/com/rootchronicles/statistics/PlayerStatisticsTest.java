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
class PlayerStatisticsTest {
    private static final LocalDate FIRST_DATE = LocalDate.of(2024, 1, 1);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void returnsFilteredProfileAndTheSampleSizeOfKnownScores() throws Exception {
        var fixture = fixture();
        registerHistory(fixture);

        mvc.perform(get("/api/v1/players/{id}", fixture.first()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("M6 Alicia"))
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.games").value(4))
                .andExpect(jsonPath("$.wins").value(1))
                .andExpect(jsonPath("$.winRate").value(25))
                .andExpect(jsonPath("$.averageScore").value(16))
                .andExpect(jsonPath("$.scoredGames").value(3))
                .andExpect(jsonPath("$.mostPlayedFaction.name").value("Alfa M6"))
                .andExpect(jsonPath("$.factionStats.length()").value(2))
                .andExpect(jsonPath("$.factionStats[0].games").value(2))
                .andExpect(jsonPath("$.factionStats[0].wins").value(1))
                .andExpect(jsonPath("$.factionStats[0].useRate").value(50))
                .andExpect(jsonPath("$.factionStats[0].winRate").value(50))
                .andExpect(jsonPath("$.factionStats[1].faction.name").value("Beta M6"))
                .andExpect(jsonPath("$.factionStats[1].winRate").value(0));

        mvc.perform(get("/api/v1/players/{id}", fixture.first())
                        .param("from", "2024-01-03").param("to", "2024-01-04")
                        .param("mapId", String.valueOf(fixture.secondMap())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.games").value(2))
                .andExpect(jsonPath("$.wins").value(0))
                .andExpect(jsonPath("$.winRate").value(0))
                .andExpect(jsonPath("$.averageScore").value(18))
                .andExpect(jsonPath("$.scoredGames").value(1))
                .andExpect(jsonPath("$.factionStats.length()").value(1))
                .andExpect(jsonPath("$.mostPlayedFaction.id").value(fixture.beta()))
                .andExpect(jsonPath("$.factionStats[0].useRate").value(100));
    }

    @Test
    void distinguishesNoHistoryFromNoKnownScoreAndHidesInactivePlayersWithoutCompletedHistory() throws Exception {
        var fixture = fixture();
        registerHistory(fixture);

        mvc.perform(get("/api/v1/players/{id}", fixture.alwaysActive()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.games").value(0))
                .andExpect(jsonPath("$.wins").value(0))
                .andExpect(jsonPath("$.winRate").value(nullValue()))
                .andExpect(jsonPath("$.averageScore").value(nullValue()))
                .andExpect(jsonPath("$.mostPlayedFaction").value(nullValue()))
                .andExpect(jsonPath("$.factionStats").isEmpty());
        mvc.perform(get("/api/v1/players/{id}", fixture.first()).param("from", "2024-01-04").param("to", "2024-01-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.games").value(1))
                .andExpect(jsonPath("$.winRate").value(0))
                .andExpect(jsonPath("$.scoredGames").value(0))
                .andExpect(jsonPath("$.averageScore").value(nullValue()));
        mvc.perform(get("/api/v1/players/{id}", fixture.first()).param("from", "2024-02-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.games").value(0))
                .andExpect(jsonPath("$.factionStats").isEmpty());
        mvc.perform(get("/api/v1/players/{id}", fixture.hidden()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLAYER_NOT_FOUND"));
    }

    @Test
    void listsVisibleAliasesWithLiteralCaseInsensitiveSearchAndAllowlistedOrder() throws Exception {
        var fixture = fixture();
        registerHistory(fixture);
        long percent = player("M6 Diana%", true);
        player("M6 DianaX", true);

        mvc.perform(get("/api/v1/players").param("q", "  m6  ").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(5))
                .andExpect(jsonPath("$.totalPages").value(5))
                .andExpect(jsonPath("$.items[0].id").value(fixture.second()));
        mvc.perform(get("/api/v1/players").param("q", "M6").param("sort", "games,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(fixture.first()))
                .andExpect(jsonPath("$.items[0].mostPlayedFaction.id").value(fixture.alpha()))
                .andExpect(jsonPath("$.items[1].id").value(fixture.second()));
        mvc.perform(get("/api/v1/players").param("q", "M6").param("sort", "winRate,desc")
                        .param("size", "2").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(fixture.alwaysActive()))
                .andExpect(jsonPath("$.items[0].winRate").value(nullValue()));
        mvc.perform(get("/api/v1/players").param("q", "dIaNa%").param("sort", "displayName,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(percent));
        mvc.perform(get("/api/v1/players").param("q", "M6").param("size", "2").param("page", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalItems").value(5));
    }

    @Test
    void countsCoalitionVictoryWithoutInventingPoints() throws Exception {
        var fixture = fixture();
        long vagabond = jdbc.queryForObject("SELECT id FROM factions WHERE code = 'VAGABOND'", Long.class);
        long game = record(fixture.admin(), FIRST_DATE, fixture.firstMap(), false);
        result(game, fixture.second(), fixture.alpha(), 1, "TRACKED", 32, "POINTS", null);
        result(game, fixture.first(), vagabond, 2, "NOT_TRACKED", null, "COALITION", fixture.second());
        result(game, fixture.alwaysActive(), fixture.beta(), 3, "TRACKED", 0, null, null);
        result(game, fixture.hidden(), fixture.rival(), 4, "UNKNOWN", null, null, null);
        jdbc.execute("SET CONSTRAINTS ALL IMMEDIATE");

        mvc.perform(get("/api/v1/players/{id}", fixture.first()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wins").value(1))
                .andExpect(jsonPath("$.winRate").value(100))
                .andExpect(jsonPath("$.averageScore").value(nullValue()))
                .andExpect(jsonPath("$.scoredGames").value(0))
                .andExpect(jsonPath("$.factionStats[0].faction.name").value("Vagabundo"));
    }

    @Test
    void validatesPlayerFiltersAndRejectsUnexpectedSorts() throws Exception {
        mvc.perform(get("/api/v1/players").param("sort", "passwordHash,asc"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("sort"));
        mvc.perform(get("/api/v1/players").param("q", "X".repeat(81)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("q"));
        mvc.perform(get("/api/v1/players/1").param("from", "2024-03-01").param("to", "2024-02-01"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("to"));
        mvc.perform(get("/api/v1/players/1").param("mapId", "0"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("mapId"));
    }

    private Fixture fixture() {
        long admin = jdbc.queryForObject(
                "INSERT INTO admin_users (username, password_hash) VALUES ('m6_fixture', 'fixture') RETURNING id", Long.class);
        return new Fixture(admin, map("AUTUMN"), map("WINTER"),
                player("M6 Alicia", false), player("M6 Bruno", true), player("M6 Carmen", true),
                player("M6 Oculto", false), faction("M6_ALPHA", "Alfa M6"), faction("M6_BETA", "Beta M6"),
                faction("M6_RIVAL", "Rival M6"));
    }

    private void registerHistory(Fixture f) {
        for (int day = 0; day < 4; day++) {
            long game = record(f.admin(), FIRST_DATE.plusDays(day), day < 2 ? f.firstMap() : f.secondMap(), false);
            Integer score = switch (day) {
                case 0 -> 30;
                case 1 -> 0;
                case 2 -> 18;
                default -> null;
            };
            result(game, f.first(), day < 2 ? f.alpha() : f.beta(), 1, score == null ? "UNKNOWN" : "TRACKED",
                    score, day == 0 ? "POINTS" : null, null);
            result(game, f.second(), f.rival(), 2, "TRACKED", day == 0 ? 20 : 31, day == 0 ? null : "POINTS", null);
        }
        long voided = record(f.admin(), FIRST_DATE.plusDays(4), f.firstMap(), true);
        result(voided, f.first(), f.beta(), 1, "TRACKED", 44, "POINTS", null);
        result(voided, f.hidden(), f.rival(), 2, "TRACKED", 9, null, null);
    }

    private long player(String alias, boolean active) {
        return jdbc.queryForObject("INSERT INTO players (display_name, active) VALUES (?, ?) RETURNING id",
                Long.class, alias, active);
    }

    private long map(String code) {
        return jdbc.queryForObject("SELECT id FROM game_maps WHERE code = ?", Long.class, code);
    }

    private long faction(String code, String name) {
        return jdbc.queryForObject("INSERT INTO factions (code, name, color_hex) VALUES (?, ?, '#254C3A') RETURNING id",
                Long.class, code, name);
    }

    private long record(long admin, LocalDate date, long map, boolean voided) {
        if (voided) {
            return jdbc.queryForObject("""
                    INSERT INTO games (played_on, map_id, setup_type, status, created_by, updated_by, voided_by, voided_at, void_reason)
                    VALUES (?, ?, 'STANDARD', 'VOIDED', ?, ?, ?, CURRENT_TIMESTAMP, 'M6 fixture') RETURNING id
                    """, Long.class, date, map, admin, admin, admin);
        }
        return jdbc.queryForObject("""
                INSERT INTO games (played_on, map_id, setup_type, created_by, updated_by)
                VALUES (?, ?, 'STANDARD', ?, ?) RETURNING id
                """, Long.class, date, map, admin, admin);
    }

    private void result(long game, long player, long faction, int seat, String scoreStatus,
                        Integer score, String victory, Long ally) {
        jdbc.update("""
                INSERT INTO game_participants (game_id, player_id, faction_id, seat_order, score_status,
                                               final_score, victory_method, coalition_partner_player_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, game, player, faction, seat, scoreStatus, score, victory, ally);
    }

    private record Fixture(long admin, long firstMap, long secondMap, long first, long second,
                           long alwaysActive, long hidden, long alpha, long beta, long rival) {
    }
}
