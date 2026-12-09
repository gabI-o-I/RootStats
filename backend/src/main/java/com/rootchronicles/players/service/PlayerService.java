package com.rootchronicles.players.service;

import com.rootchronicles.common.error.DomainException;
import com.rootchronicles.common.error.DomainException.Code;
import com.rootchronicles.players.dto.PlayerCatalog;
import com.rootchronicles.players.entity.Player;
import com.rootchronicles.players.repository.PlayerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static com.rootchronicles.common.catalog.CatalogWriteSupport.requireActive;
import static com.rootchronicles.common.catalog.CatalogWriteSupport.requireId;
import static com.rootchronicles.common.catalog.CatalogWriteSupport.requireName;
import static com.rootchronicles.common.catalog.CatalogWriteSupport.saveWithUniqueCheck;

@Service
@PreAuthorize("hasRole('ADMIN')")
public class PlayerService {
    private static final int MAX_ALIAS_LENGTH = 80;

    private final PlayerRepository players;

    public PlayerService(PlayerRepository players) {
        this.players = players;
    }

    @Transactional(readOnly = true)
    public Page<PlayerCatalog.Item> listPlayers(int page, int size) {
        if (page < 0) {
            throw new DomainException(Code.INVALID_INPUT, "page", "Indica una página mayor o igual a cero.");
        }
        if (size < 1 || size > 100) {
            throw new DomainException(Code.INVALID_INPUT, "size", "Indica entre 1 y 100 elementos por página.");
        }
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new DomainException(Code.INVALID_INPUT, "page", "La página solicitada está fuera del rango admitido.");
        }
        return players.findAll(PageRequest.of(page, size, Sort.by("displayName", "id")))
                .map(PlayerService::toItem);
    }

    @Transactional
    public PlayerCatalog.Item createPlayer(PlayerCatalog.Create input) {
        var player = new Player(requireName(input.displayName(), MAX_ALIAS_LENGTH, "displayName"), Instant.now());
        return toItem(saveWithUniqueCheck(() -> players.saveAndFlush(player)));
    }

    @Transactional
    public PlayerCatalog.Item updatePlayer(long id, PlayerCatalog.Update input) {
        var player = players.findById(requireId(id)).orElseThrow(() ->
                new DomainException(Code.PLAYER_NOT_FOUND, "id", "No existe el jugador."));
        player.update(requireName(input.displayName(), MAX_ALIAS_LENGTH, "displayName"),
                requireActive(input.active()), Instant.now());
        return toItem(saveWithUniqueCheck(() -> players.saveAndFlush(player)));
    }

    private static PlayerCatalog.Item toItem(Player player) {
        return new PlayerCatalog.Item(player.getId(), player.getDisplayName(), player.isActive());
    }
}
