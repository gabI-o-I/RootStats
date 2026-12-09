package com.rootchronicles.games;

import com.rootchronicles.audit.entity.GameAuditEvent.EventType;
import com.rootchronicles.common.error.ApiProblem.FieldError;
import com.rootchronicles.common.error.DomainException;
import com.rootchronicles.common.error.DomainException.Code;
import com.rootchronicles.games.dto.AdminGame;
import com.rootchronicles.games.dto.GameView;
import com.rootchronicles.games.dto.GameInput;
import com.rootchronicles.games.dto.GameInput.Participant;
import com.rootchronicles.games.entity.Game.SetupType;
import com.rootchronicles.games.entity.Game.Status;
import com.rootchronicles.games.entity.GameParticipant.ScoreStatus;
import com.rootchronicles.games.entity.GameParticipant.VictoryMethod;
import com.rootchronicles.games.service.GameService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("dev")
@EnabledIfEnvironmentVariable(named = "ROOTSTATS_DB_TESTS", matches = "true")
@WithMockUser(username = "m4_fixture", roles = "ADMIN")
@Transactional
class GameRegistrationTest {
    private static final String ADMIN = "m4_fixture";

    @Autowired
    private GameService games;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private Clock clock;

    @Test
    void recordsEditsReconcilesParticipantsAndVoidsWithAudit() {
        var fixture = fixture();
        var game = register(fixture);
        validateDatabase();
        assertThat(game.version()).isZero();
        assertThat(games.detail(game.id()).participants()).hasSize(2);

        var edited = games.update(game.id(), input(fixture.map(), game.version(),
                tracked(fixture.first(), fixture.firstFaction(), 2, 33, VictoryMethod.POINTS),
                tracked(fixture.second(), fixture.secondFaction(), 1, 0, null),
                tracked(fixture.third(), fixture.thirdFaction(), 3, 12, null)), ADMIN);
        validateDatabase();
        assertThat(edited.version()).isEqualTo(1);
        assertThat(games.detail(game.id()).participants()).extracting(row -> row.player().id())
                .containsExactly(fixture.second(), fixture.first(), fixture.third());

        assertDomain(() -> games.update(game.id(), input(fixture.map(), game.version(),
                        tracked(fixture.first(), fixture.firstFaction(), 1, 30, VictoryMethod.POINTS),
                        tracked(fixture.second(), fixture.secondFaction(), 2, 0, null)), ADMIN),
                Code.VERSION_CONFLICT, "version");
    }

    @Test
    void keepsVoidedRecordsOutOfDefaultHistoryAndPreservesTheirParticipants() {
        var fixture = fixture();
        var game = register(fixture);
        var removed = games.update(game.id(), input(fixture.map(), game.version(),
                tracked(fixture.first(), fixture.firstFaction(), 1, 30, VictoryMethod.POINTS),
                tracked(fixture.third(), fixture.thirdFaction(), 2, 2, null)), ADMIN);
        validateDatabase();
        assertThat(removed.participants()).extracting(row -> row.player().id())
                .containsExactly(fixture.first(), fixture.third());

        var voided = games.voidGame(game.id(), new GameInput.VoidRequest(removed.version(), "Registro de prueba duplicado"), ADMIN);
        validateDatabase();
        assertThat(voided.status()).isEqualTo(Status.VOIDED);
        assertThat(voided.version()).isEqualTo(2);
        assertThat(games.list(0, 100, false).items()).noneMatch(row -> row.id() == game.id());
        assertThat(games.list(0, 100, true).items()).anyMatch(row -> row.id() == game.id() && row.participantCount() == 2);
        assertThat(games.history(game.id())).extracting(event -> event.eventType())
                .containsExactly(EventType.VOIDED, EventType.UPDATED, EventType.CREATED);
        var audit = games.history(game.id()).getFirst();
        assertThat(audit.beforeState().get("status").asText()).isEqualTo("COMPLETED");
        assertThat(audit.afterState().get("status").asText()).isEqualTo("VOIDED");
        assertThat(audit.reason()).isEqualTo("Registro de prueba duplicado");
        assertDomain(() -> games.voidGame(game.id(), new GameInput.VoidRequest(voided.version(), "Repetido"), ADMIN),
                Code.GAME_VOIDED, "status");
    }

    @Test
    void warnsAboutDuplicatesWithoutBlockingAndReportsInvalidScores() {
        var fixture = fixture();
        var original = register(fixture);
        var duplicate = register(fixture);
        validateDatabase();
        assertThat(duplicate.id()).isNotEqualTo(original.id());
        assertThat(duplicate.warnings()).extracting(AdminGame.Warning::code).containsExactly("POSSIBLE_DUPLICATE");

        assertDomain(() -> games.create(input(fixture.map(), null,
                        tracked(fixture.first(), fixture.firstFaction(), 1, 29, VictoryMethod.POINTS),
                        tracked(fixture.second(), fixture.secondFaction(), 1, 31, null)), ADMIN),
                Code.INVALID_GAME, "participants[0].victoryMethod", "participants[1].seatOrder", "participants[1].finalScore");
    }

    @Test
    void acceptsSharedCoalitionVictoryAndRejectsInconsistentResults() {
        var fixture = fixture();
        var coalition = new Participant(fixture.fourth(), fixture.vagabond(), 4,
                ScoreStatus.NOT_TRACKED, null, VictoryMethod.COALITION, fixture.first());
        var first = tracked(fixture.first(), fixture.firstFaction(), 1, 30, VictoryMethod.POINTS);
        var second = tracked(fixture.second(), fixture.secondFaction(), 2, 15, null);
        var third = tracked(fixture.third(), fixture.thirdFaction(), 3, 12, null);

        var game = games.create(input(fixture.map(), null, first, second, third, coalition), ADMIN);
        validateDatabase();
        assertThat(games.detail(game.id()).participants().stream().filter(row -> row.victoryMethod() != null))
                .extracting(GameView.Participant::victoryMethod)
                .containsExactly(VictoryMethod.POINTS, VictoryMethod.COALITION);

        var invalidAlly = new Participant(fixture.fourth(), fixture.vagabond(), 4,
                ScoreStatus.NOT_TRACKED, null, VictoryMethod.COALITION, fixture.second());
        assertDomain(() -> games.create(input(fixture.map(), null, first, second, third, invalidAlly), ADMIN),
                Code.INVALID_GAME, "participants[3].victoryMethod");
    }

    @Test
    void requiresConfirmationForSimultaneousPoints() {
        var fixture = fixture();
        var first = tracked(fixture.first(), fixture.firstFaction(), 1, 30, VictoryMethod.POINTS);
        var second = tracked(fixture.second(), fixture.secondFaction(), 2, 31, VictoryMethod.POINTS);
        var confirmation = new GameInput(LocalDate.now(clock), fixture.map(), SetupType.CUSTOM, null, null,
                List.of(first, second), true, null);
        assertThat(games.create(confirmation, ADMIN).participants())
                .extracting(GameView.Participant::victoryMethod).containsOnly(VictoryMethod.POINTS);
        validateDatabase();

        assertDomain(() -> games.create(input(fixture.map(), null, first, second), ADMIN),
                Code.INVALID_GAME, "simultaneousPointsConfirmed");
    }

    @Test
    void rejectsExtraCopiesOfTheSameFaction() {
        var fixture = fixture();
        assertDomain(() -> games.create(input(fixture.map(), null,
                        tracked(fixture.first(), fixture.firstFaction(), 1, 30, VictoryMethod.POINTS),
                        tracked(fixture.second(), fixture.firstFaction(), 2, 0, null)), ADMIN),
                Code.INVALID_GAME, "participants[1].factionId");
    }

    @Test
    void retainsInactiveHistoricalChoicesButRejectsNewUse() {
        var fixture = fixture();
        var game = register(fixture);
        jdbc.update("UPDATE players SET active = false WHERE id = ?", fixture.first());
        jdbc.update("UPDATE factions SET active = false WHERE id = ?", fixture.firstFaction());
        jdbc.update("UPDATE game_maps SET active = false WHERE id = ?", fixture.map());
        entityManager.clear();
        var first = tracked(fixture.first(), fixture.firstFaction(), 1, 30, VictoryMethod.POINTS);
        var second = tracked(fixture.second(), fixture.secondFaction(), 2, 12, null);
        var edited = games.update(game.id(), input(fixture.map(), game.version(), first, second), ADMIN);
        assertThat(edited.version()).isEqualTo(1);
        validateDatabase();

        assertDomain(() -> games.create(input(fixture.map(), null, first, second), ADMIN),
                Code.INVALID_GAME, "mapId", "participants[0].playerId", "participants[0].factionId");
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void rollsBackTheEntireWriteIfTheAuditInsertFails() {
        long originalGames = jdbc.queryForObject("SELECT count(*) FROM games", Long.class);
        long originalParticipants = jdbc.queryForObject("SELECT count(*) FROM game_participants", Long.class);
        long originalAudit = jdbc.queryForObject("SELECT count(*) FROM game_audit_events", Long.class);

        assertThatThrownBy(() -> transactions.executeWithoutResult(status -> {
            var fixture = fixture();
            jdbc.execute("""
                    CREATE FUNCTION pg_temp.m4_reject_audit() RETURNS trigger LANGUAGE plpgsql AS $$
                    BEGIN
                        RAISE EXCEPTION 'test audit failure' USING ERRCODE = '23514';
                    END
                    $$
                    """);
            jdbc.execute("""
                    CREATE TRIGGER m4_reject_audit BEFORE INSERT ON game_audit_events
                    FOR EACH ROW EXECUTE FUNCTION pg_temp.m4_reject_audit()
                    """);
            register(fixture);
        })).isInstanceOf(DataIntegrityViolationException.class);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM games", Long.class)).isEqualTo(originalGames);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM game_participants", Long.class)).isEqualTo(originalParticipants);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM game_audit_events", Long.class)).isEqualTo(originalAudit);
    }

    private AdminGame register(Fixture fixture) {
        return games.create(input(fixture.map(), null,
                tracked(fixture.first(), fixture.firstFaction(), 1, 30, VictoryMethod.POINTS),
                tracked(fixture.second(), fixture.secondFaction(), 2, 0, null)), ADMIN);
    }

    private GameInput input(long map, Long version, Participant... participants) {
        return new GameInput(LocalDate.now(clock), map, SetupType.STANDARD, null, "Nota administrativa",
                List.of(participants), false, version);
    }

    private static Participant tracked(long player, long faction, int seat, int score, VictoryMethod winner) {
        return new Participant(player, faction, seat, ScoreStatus.TRACKED, score, winner, null);
    }

    private Fixture fixture() {
        jdbc.update("INSERT INTO admin_users (username, password_hash) VALUES (?, 'fixture')", ADMIN);
        return new Fixture(
                jdbc.queryForObject("SELECT id FROM game_maps WHERE code = 'AUTUMN'", Long.class),
                player("M4 Primer jugador"), player("M4 Segundo jugador"), player("M4 Tercer jugador"), player("M4 Cuarto jugador"),
                faction("MARQUISE"), faction("EYRIE"), faction("WOODLAND_ALLIANCE"), faction("VAGABOND"));
    }

    private long player(String name) {
        return jdbc.queryForObject("INSERT INTO players (display_name) VALUES (?) RETURNING id", Long.class, name);
    }

    private long faction(String code) {
        return jdbc.queryForObject("SELECT id FROM factions WHERE code = ?", Long.class, code);
    }

    private void validateDatabase() {
        jdbc.execute("SET CONSTRAINTS ALL IMMEDIATE");
        jdbc.execute("SET CONSTRAINTS ALL DEFERRED");
        entityManager.clear();
    }

    private static void assertDomain(Runnable command, Code code, String... fields) {
        assertThatThrownBy(command::run).isInstanceOfSatisfying(DomainException.class, error -> {
            assertThat(error.getCode()).isEqualTo(code);
            assertThat(error.getErrors()).extracting(FieldError::field).contains(fields);
        });
    }

    private record Fixture(long map, long first, long second, long third, long fourth,
                           long firstFaction, long secondFaction, long thirdFaction, long vagabond) {
    }
}
