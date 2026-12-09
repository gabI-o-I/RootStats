package com.rootchronicles.security.service;

import com.rootchronicles.security.entity.AdminUser;
import com.rootchronicles.security.repository.AdminUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.regex.Pattern;

@Component
@Profile("bootstrap-admin")
public class AdminBootstrap implements ApplicationRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(AdminBootstrap.class);
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,79}");

    private final AdminUserRepository users;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final Environment environment;

    public AdminBootstrap(AdminUserRepository users, JdbcTemplate jdbc, PasswordEncoder passwords,
                          Environment environment) {
        this.users = users;
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.environment = environment;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String username = environment.getProperty("ROOTSTATS_ADMIN_USERNAME", "").strip();
        String password = environment.getProperty("ROOTSTATS_ADMIN_PASSWORD", "");

        if (!USERNAME.matcher(username).matches()) {
            throw new IllegalArgumentException("ROOTSTATS_ADMIN_USERNAME debe tener entre 1 y 80 caracteres: letras, dígitos, punto, guion o guion bajo.");
        }
        if (password.isBlank() || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("ROOTSTATS_ADMIN_PASSWORD debe tener al menos 12 caracteres y como máximo 72 bytes UTF-8.");
        }

        // Serialize the first-account check across concurrent bootstrap processes.
        jdbc.execute("LOCK TABLE admin_users IN SHARE ROW EXCLUSIVE MODE");
        if (users.count() != 0) {
            throw new IllegalStateException("El bootstrap requiere un esquema sin cuentas administrativas.");
        }
        users.saveAndFlush(new AdminUser(username, passwords.encode(password), Instant.now()));
        LOGGER.info("Primera cuenta administrativa creada.");
    }
}
