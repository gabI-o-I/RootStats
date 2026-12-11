package com.rootchronicles.security.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rootchronicles.common.error.ApiProblem;
import com.rootchronicles.security.repository.AdminUserRepository;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SecurityConfig {
    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, ObjectMapper mapper, AdminUserRepository users,
                                    @Value("${server.servlet.session.cookie.secure:true}") boolean secureCookies)
            throws Exception {
        var csrfTokens = new CookieCsrfTokenRepository();
        csrfTokens.setCookieCustomizer(cookie -> cookie.path("/").httpOnly(true).secure(secureCookies).sameSite("Lax"));

        return http
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/health", "/api/v1/catalogs",
                                "/api/v1/home", "/api/v1/statistics", "/api/v1/games", "/api/v1/games/*",
                                "/api/v1/players", "/api/v1/players/*",
                                "/api/v1/auth/me", "/api/v1/auth/csrf").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, failure) ->
                                ApiProblem.write(mapper, request, response, HttpStatus.UNAUTHORIZED,
                                        "AUTHENTICATION_REQUIRED", "Inicia sesión para continuar."))
                        .accessDeniedHandler((request, response, failure) -> {
                            boolean invalidCsrf = failure instanceof CsrfException;
                            ApiProblem.write(mapper, request, response, HttpStatus.FORBIDDEN,
                                    invalidCsrf ? "INVALID_CSRF" : "ACCESS_DENIED",
                                    invalidCsrf ? "Renueva el token de seguridad y vuelve a intentarlo."
                                            : "No tienes permiso para realizar esta operación.");
                        }))
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens))
                .requestCache(cache -> cache.disable())
                .sessionManagement(sessions -> sessions.sessionFixation(session -> session.changeSessionId()))
                .formLogin(form -> form.loginPage("/login").loginProcessingUrl("/api/v1/auth/login")
                        .successHandler((request, response, authentication) ->
                                response.setStatus(HttpServletResponse.SC_NO_CONTENT))
                        .failureHandler((request, response, failure) ->
                                LoginAttemptFilter.invalidCredentials(mapper, request, response)))
                .logout(logout -> logout.logoutUrl("/api/v1/auth/logout")
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((request, response, authentication) ->
                                response.setStatus(HttpServletResponse.SC_NO_CONTENT)))
                .addFilterAfter(new ActiveAdminFilter(users), SecurityContextHolderFilter.class)
                .addFilterBefore(new LoginAttemptFilter(mapper), UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
