package com.rootchronicles.security.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rootchronicles.common.error.ApiProblem;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

final class LoginAttemptFilter extends OncePerRequestFilter {
    private static final long WINDOW_NANOS = Duration.ofMinutes(1).toNanos();
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_KEYS = 10_000;

    private final Map<String, Window> attempts = new LinkedHashMap<>();
    private final ObjectMapper mapper;

    LoginAttemptFilter(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod())
                || !request.getRequestURI().equals(request.getContextPath() + "/api/v1/auth/login");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String contentType = request.getContentType();
        if (contentType == null
                || !MediaType.APPLICATION_FORM_URLENCODED_VALUE.equalsIgnoreCase(contentType.split(";", 2)[0].trim())) {
            ApiProblem.write(mapper, request, response, HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "INVALID_LOGIN_FORMAT", "Envía las credenciales como datos de formulario.");
            return;
        }
        if (request.getQueryString() != null) {
            ApiProblem.write(mapper, request, response, HttpStatus.BAD_REQUEST,
                    "INVALID_LOGIN_FORMAT", "Envía las credenciales en el cuerpo de la solicitud.");
            return;
        }
        String submittedUsername = request.getParameter("username");
        String username = submittedUsername == null ? "" : submittedUsername.strip();
        String userKey = username.isEmpty() || username.length() > 80
                ? null : "user:" + username.toLowerCase(Locale.ROOT);
        if (!tryAcquire("ip:" + request.getRemoteAddr(), userKey)) {
            response.setHeader(HttpHeaders.RETRY_AFTER, "60");
            ApiProblem.write(mapper, request, response, HttpStatus.TOO_MANY_REQUESTS,
                    "TOO_MANY_LOGIN_ATTEMPTS", "Demasiados intentos. Vuelve a intentarlo en un minuto.");
            return;
        }

        String password = request.getParameter("password");
        if (userKey == null || password == null || password.length() > 72
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            invalidCredentials(mapper, request, response);
            return;
        }
        chain.doFilter(request, response);
    }

    private synchronized boolean tryAcquire(String ipKey, String userKey) {
        long now = System.nanoTime();
        Iterator<Window> oldestFirst = attempts.values().iterator();
        while (oldestFirst.hasNext() && now - oldestFirst.next().startedAt >= WINDOW_NANOS) {
            oldestFirst.remove();
        }

        Window ip = attempts.get(ipKey);
        Window user = userKey == null ? null : attempts.get(userKey);
        int newKeys = (ip == null ? 1 : 0) + (userKey != null && user == null ? 1 : 0);
        if (attempts.size() + newKeys > MAX_KEYS
                || (ip != null && ip.count >= MAX_ATTEMPTS)
                || (user != null && user.count >= MAX_ATTEMPTS)) {
            return false;
        }

        attempts.computeIfAbsent(ipKey, key -> new Window(now)).count++;
        if (userKey != null) {
            attempts.computeIfAbsent(userKey, key -> new Window(now)).count++;
        }
        return true;
    }

    static void invalidCredentials(ObjectMapper mapper, HttpServletRequest request,
                                   HttpServletResponse response) throws IOException {
        ApiProblem.write(mapper, request, response, HttpStatus.UNAUTHORIZED,
                "INVALID_CREDENTIALS", "Usuario o contraseña incorrectos.");
    }

    private static final class Window {
        private final long startedAt;
        private int count;

        private Window(long startedAt) {
            this.startedAt = startedAt;
        }
    }
}
