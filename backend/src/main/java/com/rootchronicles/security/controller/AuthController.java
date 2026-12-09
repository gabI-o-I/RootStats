package com.rootchronicles.security.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    @GetMapping("/me")
    public SessionResponse session(@AuthenticationPrincipal UserDetails user) {
        if (user == null) {
            return new SessionResponse(false, null, null);
        }
        var role = user.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())) ? "ADMIN" : null;
        return new SessionResponse(true, user.getUsername(), role);
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getToken(), token.getHeaderName());
    }

    public record SessionResponse(boolean authenticated, String username, String role) {
    }

    public record CsrfResponse(String token, String headerName) {
    }
}
