package com.rootchronicles.games.service;

import com.rootchronicles.audit.entity.GameAuditEvent.EventType;
import com.rootchronicles.audit.service.GameAuditService;
import com.rootchronicles.audit.service.GameAuditService.AuditRecord;
import com.rootchronicles.common.error.DomainException;
import com.rootchronicles.common.error.DomainException.Code;
import com.rootchronicles.common.pagination.PageResponse;
import com.rootchronicles.common.pagination.PaginationPolicy;
import com.rootchronicles.games.dto.AdminGame;
import com.rootchronicles.games.dto.AdminGame.Summary;
import com.rootchronicles.games.dto.AdminGame.Warning;
import com.rootchronicles.games.dto.GameInput;
import com.rootchronicles.games.dto.GameInput.VoidRequest;
import com.rootchronicles.games.entity.Game;
import com.rootchronicles.games.entity.Game.Status;
import com.rootchronicles.games.entity.GameParticipant;
import com.rootchronicles.games.repository.GameParticipantRepository;
import com.rootchronicles.games.repository.GameRepository;
import com.rootchronicles.games.service.GameValidator.ResolvedGame;
import com.rootchronicles.security.entity.AdminUser;
import com.rootchronicles.security.repository.AdminUserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.rootchronicles.common.catalog.CatalogWriteSupport.requireId;

@Service
@PreAuthorize("hasRole('ADMIN')")
public class GameService {
    private final GameRepository games;
    private final GameParticipantRepository participants;
    private final AdminUserRepository users;
    private final GameValidator validator;
    private final GameAuditService audit;
    private final Clock clock;

    public GameService(GameRepository games, GameParticipantRepository participants, AdminUserRepository users,
                       GameValidator validator, GameAuditService audit, Clock clock) {
        this.games = games;
        this.participants = participants;
        this.users = users;
        this.validator = validator;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<Summary> list(int page, int size, boolean includeVoided) {
        var result = games.findHistory(includeVoided, PaginationPolicy.pageRequest(page, size,
                Sort.by(Sort.Direction.DESC, "playedOn", "id")));
        var gameIds = result.stream().map(Game::getId).toList();
        Map<Long, List<GameParticipant>> byGame = gameIds.isEmpty() ? Map.of()
                : participants.findByGameIdIn(gameIds).stream()
                    .collect(Collectors.groupingBy(participant -> participant.getGame().getId()));
        return PageResponse.from(result.map(game ->
                AdminGameMapper.summary(game, byGame.getOrDefault(game.getId(), List.of()))));
    }

    @Transactional(readOnly = true)
    public AdminGame detail(long id) {
        return AdminGameMapper.detail(games.findDetailsById(requireId(id)).orElseThrow(GameService::notFound), List.of());
    }

    @Transactional(readOnly = true)
    public List<AuditRecord> history(long id) {
        if (!games.existsById(requireId(id))) {
            throw notFound();
        }
        return audit.history(id);
    }

    @Transactional
    public AdminGame create(GameInput input, String username) {
        var actor = activeAdmin(username);
        var resolved = validator.validate(input, null);
        var now = timestamp();
        var game = new Game(actor, now);
        apply(game, input, resolved, actor, now);
        games.saveAndFlush(game);
        return recordWrite(game, actor, EventType.CREATED, null);
    }

    @Transactional
    public AdminGame update(long id, GameInput input, String username) {
        var actor = activeAdmin(username);
        var game = editableGame(id, input.version());
        var resolved = validator.validate(input, game);
        var before = AdminGameMapper.detail(game, List.of());
        apply(game, input, resolved, actor, nextTimestamp(game));
        games.flush();
        return recordWrite(game, actor, EventType.UPDATED, before);
    }

    @Transactional
    public AdminGame voidGame(long id, VoidRequest request, String username) {
        var actor = activeAdmin(username);
        var game = editableGame(id, request.version());
        String reason = request.reason() == null ? "" : request.reason().strip();
        if (reason.isBlank() || reason.indexOf('\0') >= 0 || reason.codePointCount(0, reason.length()) > 500) {
            throw new DomainException(Code.INVALID_INPUT, "reason", "Indica un motivo de hasta 500 caracteres.");
        }
        var before = AdminGameMapper.detail(game, List.of());
        game.voidGame(actor, reason, nextTimestamp(game));
        games.flush();
        var after = AdminGameMapper.detail(game, List.of());
        audit.record(game, actor, EventType.VOIDED, before, after, reason);
        return after;
    }

    private AdminGame recordWrite(Game game, AdminUser actor, EventType type, AdminGame before) {
        var snapshot = AdminGameMapper.detail(game, List.of());
        audit.record(game, actor, type, before, snapshot, null);
        var playerIds = game.getParticipants().stream().map(participant -> participant.getPlayer().getId())
                .collect(Collectors.toSet());
        if (games.hasDuplicate(game.getId(), game.getPlayedOn(), game.getMap().getId(), playerIds, playerIds.size())) {
            return AdminGameMapper.detail(game, List.of(new Warning("POSSIBLE_DUPLICATE",
                    "Ya existe una partida con la misma fecha, el mismo mapa y los mismos jugadores.")));
        }
        return snapshot;
    }

    private static void apply(Game game, GameInput input, ResolvedGame resolved, AdminUser actor, Instant now) {
        String notes = input.notes() == null || input.notes().isBlank() ? null : input.notes();
        game.update(input.playedOn(), resolved.map(), input.setupType(), input.durationMinutes(), notes, actor, now);

        var existing = game.getParticipants().stream()
                .collect(Collectors.toMap(participant -> participant.getPlayer().getId(), Function.identity()));
        var updatedPlayerIds = resolved.participants().stream().map(row -> row.player().getId()).collect(Collectors.toSet());
        game.retainParticipants(updatedPlayerIds);

        for (var row : resolved.participants()) {
            var participant = existing.get(row.player().getId());
            if (participant == null) {
                participant = new GameParticipant(game, row.player());
                game.addParticipant(participant);
            }
            var fields = row.input();
            Short seat = fields.seatOrder() == null ? null : fields.seatOrder().shortValue();
            participant.update(row.faction(), seat, fields.scoreStatus(), fields.finalScore(),
                    fields.victoryMethod(), fields.coalitionPartnerPlayerId());
        }
    }

    private AdminUser activeAdmin(String username) {
        return users.findActiveByUsernameIgnoringCase(username).orElseThrow(() ->
                new DomainException(Code.ACCESS_DENIED, "", "La cuenta administrativa está inactiva."));
    }

    private Game editableGame(long id, Long version) {
        if (version == null || version < 0) {
            throw new DomainException(Code.INVALID_INPUT, "version", "Indica la versión que estás editando.");
        }
        var game = games.findById(requireId(id)).orElseThrow(GameService::notFound);
        if (!version.equals(game.getVersion())) {
            throw new DomainException(Code.VERSION_CONFLICT, "version",
                    "La partida cambió desde que se abrió. Consulta la versión actual.");
        }
        if (game.getStatus() == Status.VOIDED) {
            throw new DomainException(Code.GAME_VOIDED, "status", "La partida ya está anulada.");
        }
        return game;
    }

    private Instant timestamp() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private Instant nextTimestamp(Game game) {
        var now = timestamp();
        return now.isAfter(game.getUpdatedAt()) ? now : game.getUpdatedAt().plus(1, ChronoUnit.MICROS);
    }

    private static DomainException notFound() {
        return new DomainException(Code.GAME_NOT_FOUND, "id", "No existe la partida.");
    }
}
