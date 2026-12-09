package com.rootchronicles.players.controller;

import com.rootchronicles.common.pagination.PageResponse;
import com.rootchronicles.players.dto.PlayerCatalog;
import com.rootchronicles.players.service.PlayerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/admin/players")
public class AdminPlayerController {
    private final PlayerService players;

    public AdminPlayerController(PlayerService players) {
        this.players = players;
    }

    @GetMapping
    public PageResponse<PlayerCatalog.Item> list(@RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return PageResponse.from(players.listPlayers(page, size));
    }

    @PostMapping
    public ResponseEntity<PlayerCatalog.Item> create(@RequestBody PlayerCatalog.Create input) {
        var player = players.createPlayer(input);
        return ResponseEntity.created(URI.create("/api/v1/admin/players/" + player.id())).body(player);
    }

    @PutMapping("/{id}")
    public PlayerCatalog.Item update(@PathVariable long id, @RequestBody PlayerCatalog.Update input) {
        return players.updatePlayer(id, input);
    }
}
