package com.rootchronicles.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rootchronicles.security.entity.AdminUser;
import com.rootchronicles.security.repository.AdminUserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@EnabledIfEnvironmentVariable(named = "ROOTSTATS_DB_TESTS", matches = "true")
@Transactional
class AdminSecurityTest {
    private static final String ROOT = "/api/v1";
    private static final String PASSWORD = "test-password-only";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private AdminUserRepository admins;

    @Autowired
    private PasswordEncoder passwords;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void visitorsCanReadCatalogsAndCannotEnterAdminRoutes() throws Exception {
        mvc.perform(get(ROOT + "/catalogs")).andExpect(status().isOk());
        mvc.perform(get(ROOT + "/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(jsonPath("$.username").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.role").value(org.hamcrest.Matchers.nullValue()));
        mvc.perform(get(ROOT + "/admin/players"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
                .andExpect(header().doesNotExist("Location"));
        mvc.perform(post(ROOT + "/admin/players").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Intento anónimo\"}").with(csrf().attach()))
                .andExpect(status().isUnauthorized());
        mvc.perform(loginRequest("visitor", PASSWORD))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVALID_CSRF"));
    }

    @Test
    void rotatesSessionAndCsrfAndProtectsWritesAndLogout() throws Exception {
        createAdmin("CatalogSecurityAdmin");
        var anonymousSession = new MockHttpSession();
        String originalSessionId = anonymousSession.getId();
        var beforeLogin = csrf();
        var result = mvc.perform(loginRequest("catalogsecurityADMIN", PASSWORD)
                        .session(anonymousSession).with(beforeLogin.attach()).with(from("192.0.2.1")))
                .andExpect(status().isNoContent())
                .andExpect(header().doesNotExist("Location"))
                .andReturn();
        var session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        assertThat(session.getId()).isNotEqualTo(originalSessionId);
        assertThat(result.getResponse().getCookie("XSRF-TOKEN").getMaxAge()).isZero();

        mvc.perform(get(ROOT + "/auth/me").session(session))
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.username").value("CatalogSecurityAdmin"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
        mvc.perform(get(ROOT + "/admin/catalogs").session(session)).andExpect(status().isOk());
        mvc.perform(get(ROOT + "/admin/players").session(session))
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.size").value(20));

        var token = csrf();
        assertThat(token.cookie().getValue()).isNotEqualTo(beforeLogin.cookie().getValue());
        mvc.perform(post(ROOT + "/admin/players").session(session).cookie(token.cookie())
                        .header(token.header(), "invalid").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Intento rechazado\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVALID_CSRF"));

        var createPlayer = mvc.perform(post(ROOT + "/admin/players").session(session).with(token.attach())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"displayName\":\"Jugador de seguridad\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();
        long playerId = mapper.readTree(createPlayer.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(put(ROOT + "/admin/players/" + playerId).session(session).with(token.attach())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Jugador de seguridad\",\"active\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));

        mvc.perform(post(ROOT + "/auth/logout").session(session)).andExpect(status().isForbidden());
        mvc.perform(post(ROOT + "/auth/logout").session(session).with(token.attach()))
                .andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get(ROOT + "/admin/catalogs")).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsAnExpiredSessionAndRevokesADeactivatedAccount() throws Exception {
        createAdmin("RevokedSecurityAdmin");
        var session = (MockHttpSession) mvc.perform(loginRequest("RevokedSecurityAdmin", PASSWORD)
                        .with(csrf().attach()).with(from("192.0.2.2")))
                .andExpect(status().isNoContent()).andReturn().getRequest().getSession(false);
        assertThat(session).isNotNull();

        mvc.perform(get(ROOT + "/admin/catalogs").cookie(new Cookie("JSESSIONID", session.getId())))
                .andExpect(status().isUnauthorized());
        jdbc.update("UPDATE admin_users SET active = false WHERE username = ?", "RevokedSecurityAdmin");
        mvc.perform(get(ROOT + "/auth/me").session(session))
                .andExpect(jsonPath("$.authenticated").value(false));
        assertThat(session.isInvalid()).isTrue();
        mvc.perform(loginRequest("RevokedSecurityAdmin", PASSWORD).with(csrf().attach()).with(from("192.0.2.2")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void limitsByIpAndNormalizedUsername() throws Exception {
        var token = csrf();
        for (int i = 0; i < 5; i++) {
            mvc.perform(loginRequest("unknown-" + i, PASSWORD).with(token.attach()).with(from("192.0.2.3")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
        mvc.perform(loginRequest("another-account", PASSWORD).with(token.attach()).with(from("192.0.2.3")))
                .andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "60"));

        for (int i = 0; i < 5; i++) {
            mvc.perform(loginRequest("unknown-shared", PASSWORD).with(token.attach()).with(from("192.0.2." + (10 + i))))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(loginRequest("unknown-shared".toUpperCase(Locale.ROOT), PASSWORD)
                        .with(token.attach()).with(from("192.0.2.15")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_LOGIN_ATTEMPTS"));
    }

    @Test
    void exposesCreationAndConflictThroughProtectedCatalogApi() throws Exception {
        createAdmin("CatalogHttpAdmin");
        var session = (MockHttpSession) mvc.perform(loginRequest("CatalogHttpAdmin", PASSWORD)
                        .with(csrf().attach()).with(from("192.0.2.4")))
                .andExpect(status().isNoContent()).andReturn().getRequest().getSession(false);
        assertThat(session).isNotNull();
        var token = csrf();
        mvc.perform(post(ROOT + "/admin/catalogs/maps").session(session).with(token.attach())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SECURITY_TEST_MAP\",\"name\":\"Mapa HTTP de prueba\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"));
        mvc.perform(post(ROOT + "/admin/catalogs/maps").session(session).with(token.attach())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SECURITY_TEST_MAP\",\"name\":\"Otro mapa HTTP\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_CODE"))
                .andExpect(jsonPath("$.errors[0].field").value("code"));
    }

    private void createAdmin(String username) {
        admins.saveAndFlush(new AdminUser(username, passwords.encode(PASSWORD), Instant.now()));
    }

    private SubmittedCsrf csrf() throws Exception {
        var response = mvc.perform(get(ROOT + "/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        var body = mapper.readTree(response.getContentAsString());
        Cookie cookie = response.getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isTrue();
        return new SubmittedCsrf(cookie, body.get("headerName").asText(), body.get("token").asText());
    }

    private static MockHttpServletRequestBuilder loginRequest(String username, String password) {
        return post(ROOT + "/auth/login").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .formField("username", username).formField("password", password);
    }

    private static RequestPostProcessor from(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }

    private record SubmittedCsrf(Cookie cookie, String header, String value) {
        RequestPostProcessor attach() {
            return request -> {
                request.setCookies(cookie);
                request.addHeader(header, value);
                return request;
            };
        }
    }
}
