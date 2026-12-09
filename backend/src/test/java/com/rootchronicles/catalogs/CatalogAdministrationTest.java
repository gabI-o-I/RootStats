package com.rootchronicles.catalogs;

import com.rootchronicles.catalogs.dto.AdminCatalog.CreateFaction;
import com.rootchronicles.catalogs.dto.AdminCatalog.CreateMap;
import com.rootchronicles.catalogs.dto.AdminCatalog.UpdateFaction;
import com.rootchronicles.catalogs.dto.AdminCatalog.UpdateMap;
import com.rootchronicles.catalogs.service.CatalogAdminService;
import com.rootchronicles.catalogs.service.CatalogService;
import com.rootchronicles.common.error.DomainException;
import com.rootchronicles.common.error.DomainException.Code;
import com.rootchronicles.players.dto.PlayerCatalog;
import com.rootchronicles.players.service.PlayerService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("dev")
@EnabledIfEnvironmentVariable(named = "ROOTSTATS_DB_TESTS", matches = "true")
@Transactional
@WithMockUser(roles = "ADMIN")
class CatalogAdministrationTest {
    @Autowired
    private CatalogAdminService adminCatalog;

    @Autowired
    private CatalogService publicCatalog;

    @Autowired
    private PlayerService players;

    @Test
    void keepsDeactivatedItemsInAdminCatalogAndExcludesThemFromPublicCatalog() {
        var faction = adminCatalog.createFaction(new CreateFaction("TEST_FACTION", " Facción de prueba ", "#aB00fF", 1));
        var map = adminCatalog.createMap(new CreateMap("TEST_MAP", " Mapa de prueba "));

        assertThat(faction.active()).isTrue();
        assertThat(faction.name()).isEqualTo("Facción de prueba");
        assertThat(map.active()).isTrue();
        assertThat(map.name()).isEqualTo("Mapa de prueba");
        assertThat(publicCatalog.findActiveCatalogs().maps()).anyMatch(item -> item.id() == map.id());
        assertThat(publicCatalog.findActiveCatalogs().factions()).anyMatch(item -> item.id() == faction.id());

        var updatedFaction = adminCatalog.updateFaction(faction.id(), new UpdateFaction("Nueva facción", "#000001", 2, false));
        var updatedMap = adminCatalog.updateMap(map.id(), new UpdateMap("Nuevo mapa", false));

        assertThat(updatedFaction.code()).isEqualTo(faction.code());
        assertThat(updatedFaction.maxCopiesPerGame()).isEqualTo(2);
        assertThat(updatedFaction.active()).isFalse();
        assertThat(updatedMap.code()).isEqualTo(map.code());
        assertThat(updatedMap.active()).isFalse();
        assertThat(adminCatalog.listCatalogs().factions()).contains(updatedFaction);
        assertThat(adminCatalog.listCatalogs().maps()).contains(updatedMap);
        assertThat(publicCatalog.findActiveCatalogs().factions()).noneMatch(item -> item.id() == faction.id());
        assertThat(publicCatalog.findActiveCatalogs().maps()).noneMatch(item -> item.id() == map.id());
    }

    @Test
    void retainsInactivePlayersInPaginatedAdminList() {
        var player = players.createPlayer(new PlayerCatalog.Create(" Alias de prueba "));
        assertThat(player.displayName()).isEqualTo("Alias de prueba");
        assertThat(player.active()).isTrue();

        var updated = players.updatePlayer(player.id(), new PlayerCatalog.Update("Alias editado", false));

        assertThat(updated.id()).isEqualTo(player.id());
        assertThat(updated.active()).isFalse();
        assertThat(players.listPlayers(0, 100).getContent()).contains(updated);
    }

    @Test
    void rejectsCaseInsensitiveAliasesEvenWhenTheExistingPlayerIsInactive() {
        var player = players.createPlayer(new PlayerCatalog.Create("Alias único de prueba"));
        players.updatePlayer(player.id(), new PlayerCatalog.Update(player.displayName(), false));

        assertDomainError(() -> players.createPlayer(new PlayerCatalog.Create(" ALIAS ÚNICO DE PRUEBA ")),
                Code.DUPLICATE_NAME, "displayName");
    }

    @Test
    void rejectsDuplicateMapCode() {
        adminCatalog.createMap(new CreateMap("TEST_MAP", "Mapa de prueba"));

        assertDomainError(() -> adminCatalog.createMap(new CreateMap("TEST_MAP", "Otro mapa")),
                Code.DUPLICATE_CODE, "code");
    }

    @Test
    void rejectsCaseInsensitiveNameConflictsOnFactionUpdate() {
        var original = adminCatalog.createFaction(new CreateFaction("TEST_ORIGINAL", "Facción inicial", "#000001", 1));
        adminCatalog.createFaction(new CreateFaction("TEST_OTHER", "Facción reservada", "#000002", 2));

        assertDomainError(() -> adminCatalog.updateFaction(original.id(),
                        new UpdateFaction(" FACCIÓN RESERVADA ", "#000001", 1, true)),
                Code.DUPLICATE_NAME, "name");
    }

    @Test
    void validatesRequiredAndBoundedValues() {
        assertDomainError(() -> adminCatalog.createMap(new CreateMap("lowercase", "Mapa")),
                Code.INVALID_INPUT, "code");
        assertDomainError(() -> adminCatalog.createFaction(new CreateFaction("TEST_FACTION", "Facción", "000001", 1)),
                Code.INVALID_INPUT, "colorHex");
        assertDomainError(() -> adminCatalog.createFaction(new CreateFaction("TEST_FACTION", "Facción", "#000001", 7)),
                Code.INVALID_INPUT, "maxCopiesPerGame");
        assertDomainError(() -> players.createPlayer(new PlayerCatalog.Create("  ")),
                Code.INVALID_INPUT, "displayName");
    }

    private static void assertDomainError(Runnable operation, Code code, String field) {
        assertThatThrownBy(operation::run).isInstanceOfSatisfying(DomainException.class, failure -> {
            assertThat(failure.getCode()).isEqualTo(code);
            assertThat(failure.getField()).isEqualTo(field);
        });
    }
}
