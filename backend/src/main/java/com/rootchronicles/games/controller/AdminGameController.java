package com.rootchronicles.games.controller;

import com.rootchronicles.audit.service.GameAuditService.AuditRecord;
import com.rootchronicles.common.pagination.PageResponse;
import com.rootchronicles.games.dto.AdminGame;
import com.rootchronicles.games.dto.AdminGame.Summary;
import com.rootchronicles.games.dto.GameInput;
import com.rootchronicles.games.dto.GameInput.VoidRequest;
import com.rootchronicles.games.service.GameService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/games")
public class AdminGameController {
    private final GameService games;

    public AdminGameController(GameService games) {
        this.games = games;
    }

    @GetMapping
    public PageResponse<Summary> list(@RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "20") int size,
                                      @RequestParam(defaultValue = "false") boolean includeVoided) {
        return games.list(page, size, includeVoided);
    }

    @GetMapping("/{id}")
    public AdminGame detail(@PathVariable long id) {
        return games.detail(id);
    }

    @GetMapping("/{id}/audit")
    public List<AuditRecord> audit(@PathVariable long id) {
        return games.history(id);
    }

    @PostMapping
    public ResponseEntity<AdminGame> create(@RequestBody GameInput input, @AuthenticationPrincipal UserDetails admin) {
        var result = games.create(input, admin.getUsername());
        return ResponseEntity.created(URI.create("/api/v1/admin/games/" + result.id())).body(result);
    }

    @PutMapping("/{id}")
    public AdminGame update(@PathVariable long id, @RequestBody GameInput input,
                            @AuthenticationPrincipal UserDetails admin) {
        return games.update(id, input, admin.getUsername());
    }

    @PatchMapping("/{id}/void")
    public AdminGame voidGame(@PathVariable long id, @RequestBody VoidRequest input,
                              @AuthenticationPrincipal UserDetails admin) {
        return games.voidGame(id, input, admin.getUsername());
    }
}
