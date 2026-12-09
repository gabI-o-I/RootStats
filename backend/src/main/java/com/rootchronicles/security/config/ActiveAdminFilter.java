package com.rootchronicles.security.config;

import com.rootchronicles.security.repository.AdminUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

final class ActiveAdminFilter extends OncePerRequestFilter {
    private final AdminUserRepository users;
    private final SecurityContextLogoutHandler logout = new SecurityContextLogoutHandler();

    ActiveAdminFilter(AdminUserRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof UserDetails
                && !users.existsByUsernameAndActiveTrue(authentication.getName())) {
            logout.logout(request, response, authentication);
        }
        chain.doFilter(request, response);
    }
}
