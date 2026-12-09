package com.rootchronicles.games;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@EnabledIfEnvironmentVariable(named = "ROOTSTATS_DB_TESTS", matches = "true")
@Transactional
class PublicHistoryTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private Clock clock;

    @Test
    void exposesOnlyCompletedGamesAndHistoricallyUsedReferences() throws Exception {
        var fixture = fixture();
        var date = LocalDate.now(clock);
        long game = record(fixture, date, fixture.map(), 80, false);
        long voided = record(fixture, date, fixture.privateMap(), 100, true);
        participant(game, fixture.first(), fixture.firstFaction(), 1, "TRACKED", 35, "POINTS");
        participant(game, fixture.second(), fixture.secondFaction(), 2, "UNKNOWN", null, null);
        participant(voided, fixture.privatePlayer(), fixture.privateFaction(), 1, "TRACKED", 30, "POINTS");
        participant(voided, fixture.second(), fixture.secondFaction(), 2, "TRACKED", 0, null);

        mvc.perform(get("/api/v1/games/{id}", game))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.map.name").value("Mapa histórico M5"))
                .andExpect(jsonPath("$.participants[0].player.displayName").value("Alias de prueba M5"))
                .andExpect(jsonPath("$.participants[0].finalScore").value(35))
                .andExpect(jsonPath("$.participants[1].scoreStatus").value("UNKNOWN"))
                .andExpect(jsonPath("$.notes").doesNotExist())
                .andExpect(jsonPath("$.createdBy").doesNotExist())
                .andExpect(jsonPath("$.version").doesNotExist())
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.voidReason").doesNotExist());

        mvc.perform(get("/api/v1/games/{id}", voided))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("GAME_NOT_FOUND"));
        mvc.perform(get("/api/v1/games").param("mapId", String.valueOf(fixture.privateMap())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(get("/api/v1/games/filters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.players[*].displayName", hasItem("Alias de prueba M5")))
                .andExpect(jsonPath("$.players[*].displayName", not(hasItem("Jugador solo anulado M5"))))
                .andExpect(jsonPath("$.maps[*].name", hasItem("Mapa histórico M5")))
                .andExpect(jsonPath("$.maps[*].name", not(hasItem("Mapa solo anulado M5"))))
                .andExpect(jsonPath("$.factions[*].name", hasItem("Facción histórica M5")))
                .andExpect(jsonPath("$.factions[*].name", not(hasItem("Facción solo anulada M5"))));
    }

    @Test
    void combinesInclusiveFiltersAndPaginatesWithAStableDateAndIdOrder() throws Exception {
        var fixture = fixture();
        var date = LocalDate.now(clock).minusDays(4);
        long first = record(fixture, date, fixture.map(), 60, false);
        long second = record(fixture, date, fixture.map(), 100, false);
        long anotherDate = record(fixture, date.minusDays(1), fixture.map(), 50, false);
        long anotherFaction = record(fixture, date, fixture.map(), 90, false);
        for (long id : List.of(first, second, anotherDate)) {
            participant(id, fixture.first(), fixture.firstFaction(), 1, "TRACKED", 30, "POINTS");
            participant(id, fixture.second(), fixture.firstFaction(), 2, "TRACKED", 14, null);
            participant(id, fixture.third(), fixture.secondFaction(), 3, "TRACKED", 12, null);
        }
        participant(anotherFaction, fixture.first(), fixture.secondFaction(), 1, "TRACKED", 30, "POINTS");
        participant(anotherFaction, fixture.third(), fixture.thirdFaction(), 2, "TRACKED", 15, null);

        for (int page = 0; page < 2; page++) {
            mvc.perform(get("/api/v1/games")
                            .param("from", date.toString()).param("to", date.toString())
                            .param("mapId", String.valueOf(fixture.map()))
                            .param("playerId", String.valueOf(fixture.third()))
                            .param("factionId", String.valueOf(fixture.firstFaction()))
                            .param("page", String.valueOf(page)).param("size", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalItems").value(2))
                    .andExpect(jsonPath("$.totalPages").value(2))
                    .andExpect(jsonPath("$.items[0].id").value(page == 0 ? second : first))
                    .andExpect(jsonPath("$.items[0].participantCount").value(3));
        }
        mvc.perform(get("/api/v1/games").param("mapId", String.valueOf(fixture.map()))
                        .param("sort", "playedOn,asc").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(anotherDate))
                .andExpect(jsonPath("$.items[1].id").value(first));
    }

    @Test
    void rejectsInvalidFiltersAndUnknownSorts() throws Exception {
        mvc.perform(get("/api/v1/games").param("sort", "notes,desc"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_FILTER"));
        mvc.perform(get("/api/v1/games").param("from", "2025-02-01").param("to", "2025-01-01"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("to"));
        mvc.perform(get("/api/v1/games").param("playerId", "-1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("playerId"));
        mvc.perform(get("/api/v1/games").param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/games").param("from", "2025-02-30")).andExpect(status().isBadRequest());
    }

    @Test
    void calculatesOverviewWithoutDuplicatingDurationsOrCountingVoidedGames() throws Exception {
        var baseline = home().get("overview");
        if (baseline.get("games").asLong() == 0) {
            assertThat(baseline.get("totalMinutes").asLong()).isZero();
            assertThat(baseline.get("averageDuration").isNull()).isTrue();
            assertThat(baseline.get("averageWinningScore").isNull()).isTrue();
            assertThat(baseline.get("averagePlayers").isNull()).isTrue();
        }

        var fixture = fixture();
        var date = LocalDate.now(clock);
        long points = record(fixture, date, fixture.map(), 85, false);
        participant(points, fixture.first(), fixture.firstFaction(), 1, "TRACKED", 32, "POINTS");
        participant(points, fixture.second(), fixture.secondFaction(), 2, "TRACKED", 0, null);
        long dominance = record(fixture, date, fixture.map(), null, false);
        participant(dominance, fixture.first(), fixture.firstFaction(), 1, "NOT_TRACKED", null, "DOMINANCE");
        participant(dominance, fixture.third(), fixture.thirdFaction(), 2, "UNKNOWN", null, null);
        long voided = record(fixture, date, fixture.privateMap(), 300, true);
        participant(voided, fixture.privatePlayer(), fixture.privateFaction(), 1, "TRACKED", 50, "POINTS");

        var result = home();
        var overview = result.get("overview");
        assertIncrease(overview, baseline, "games", 2);
        assertIncrease(overview, baseline, "uniquePlayers", 3);
        assertIncrease(overview, baseline, "usedFactions", 3);
        assertIncrease(overview, baseline, "totalMinutes", 85);
        assertIncrease(overview, baseline, "timedGames", 1);
        assertIncrease(overview, baseline, "scoredWinners", 1);
        if (baseline.get("games").asLong() == 0) {
            assertThat(overview.get("averageDuration").decimalValue()).isEqualByComparingTo("85");
            assertThat(overview.get("averageWinningScore").decimalValue()).isEqualByComparingTo("32");
            assertThat(overview.get("averagePlayers").decimalValue()).isEqualByComparingTo("2");
        }
        assertThat(result.get("latestGames").get(0).get("id").asLong()).isEqualTo(dominance);
        assertThat(result.get("latestGames").get(0).get("winners").get(0).get("finalScore").isNull()).isTrue();
    }

    @Test
    void showsAtMostFiveLatestGamesAndPreservesMultipleWinners() throws Exception {
        var fixture = fixture();
        var date = LocalDate.now(clock);
        var ids = new ArrayList<Long>();
        for (int index = 0; index < 6; index++) {
            long game = record(fixture, date, fixture.map(), 60 + index, false);
            participant(game, fixture.first(), fixture.firstFaction(), 1, "TRACKED", 30, "POINTS");
            participant(game, fixture.second(), fixture.secondFaction(), 2, "TRACKED", 31, "POINTS");
            ids.add(game);
        }
        record(fixture, date, fixture.privateMap(), null, true);

        var expected = ids.reversed().subList(0, 5);
        var latest = home().get("latestGames");
        assertThat(latest).hasSize(5);
        for (int index = 0; index < expected.size(); index++) {
            assertThat(latest.get(index).get("id").asLong()).isEqualTo(expected.get(index));
            assertThat(latest.get(index).get("winners")).hasSize(2);
            assertThat(latest.get(index).has("notes")).isFalse();
        }
    }

    private JsonNode home() throws Exception {
        var response = mvc.perform(get("/api/v1/home")).andExpect(status().isOk()).andReturn().getResponse();
        return mapper.readTree(response.getContentAsByteArray());
    }

    private static void assertIncrease(JsonNode current, JsonNode baseline, String key, int count) {
        assertThat(current.get(key).asLong()).isEqualTo(baseline.get(key).asLong() + count);
    }

    private Fixture fixture() {
        long admin = jdbc.queryForObject("INSERT INTO admin_users (username, password_hash) VALUES ('m5_fixture', 'fixture') RETURNING id", Long.class);
        long map = map("M5_HISTORY", "Mapa histórico M5");
        long privateMap = map("M5_VOID", "Mapa solo anulado M5");
        return new Fixture(admin, map, privateMap,
                player("Alias de prueba M5", false), player("Rival de prueba M5", true),
                player("Tercer jugador M5", true), player("Jugador solo anulado M5", true),
                faction("M5_FIRST", "Facción histórica M5", false), faction("M5_SECOND", "Facción rival M5", true),
                faction("M5_THIRD", "Tercera facción M5", true), faction("M5_VOID", "Facción solo anulada M5", true));
    }

    private long map(String code, String name) {
        return jdbc.queryForObject("INSERT INTO game_maps (code, name, active) VALUES (?, ?, false) RETURNING id",
                Long.class, code, name);
    }

    private long player(String name, boolean active) {
        return jdbc.queryForObject("INSERT INTO players (display_name, active) VALUES (?, ?) RETURNING id",
                Long.class, name, active);
    }

    private long faction(String code, String name, boolean active) {
        return jdbc.queryForObject("""
                INSERT INTO factions (code, name, color_hex, active, max_copies_per_game)
                VALUES (?, ?, '#254C3A', ?, 2) RETURNING id
                """, Long.class, code, name, active);
    }

    private long record(Fixture fixture, LocalDate date, long map, Integer minutes, boolean voided) {
        if (voided) {
            return jdbc.queryForObject("""
                    INSERT INTO games (played_on, map_id, setup_type, duration_minutes, notes, status,
                                       created_by, updated_by, voided_at, voided_by, void_reason)
                    VALUES (?, ?, 'STANDARD', ?, 'Nota privada M5', 'VOIDED', ?, ?, CURRENT_TIMESTAMP, ?, 'Motivo privado')
                    RETURNING id
                    """, Long.class, date, map, minutes, fixture.admin(), fixture.admin(), fixture.admin());
        }
        return jdbc.queryForObject("""
                INSERT INTO games (played_on, map_id, setup_type, duration_minutes, notes, created_by, updated_by)
                VALUES (?, ?, 'STANDARD', ?, 'Nota privada M5', ?, ?) RETURNING id
                """, Long.class, date, map, minutes, fixture.admin(), fixture.admin());
    }

    private void participant(long game, long player, long faction, int seat, String scoreStatus,
                             Integer score, String victory) {
        jdbc.update("""
                INSERT INTO game_participants (game_id, player_id, faction_id, seat_order, score_status, final_score, victory_method)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, game, player, faction, seat, scoreStatus, score, victory);
    }

    private record Fixture(long admin, long map, long privateMap, long first, long second, long third, long privatePlayer,
                           long firstFaction, long secondFaction, long thirdFaction, long privateFaction) {
    }
}
