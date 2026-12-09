package com.rootchronicles.common.catalog;

import com.rootchronicles.common.error.DomainException;
import com.rootchronicles.common.error.DomainException.Code;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.function.Supplier;

public final class CatalogWriteSupport {
    private CatalogWriteSupport() {
    }

    public static String requireName(String input, int maxLength, String field) {
        String name = input == null ? "" : input.strip();
        if (name.isBlank() || name.codePointCount(0, name.length()) > maxLength || name.indexOf('\0') >= 0) {
            throw new DomainException(Code.INVALID_INPUT, field,
                    "El nombre debe tener entre 1 y " + maxLength + " caracteres válidos.");
        }
        return name;
    }

    public static boolean requireActive(Boolean active) {
        if (active == null) {
            throw new DomainException(Code.INVALID_INPUT, "active", "Indica si el elemento está activo.");
        }
        return active;
    }

    public static long requireId(long id) {
        if (id <= 0) {
            throw new DomainException(Code.INVALID_INPUT, "id", "Indica un identificador positivo.");
        }
        return id;
    }

    public static <T> T saveWithUniqueCheck(Supplier<T> save) {
        try {
            return save.get();
        } catch (DataIntegrityViolationException failure) {
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && "23505".equals(violation.getSQLState())) {
                    throw translateUniqueConstraint(violation.getConstraintName(), failure);
                }
            }
            throw failure;
        }
    }

    private static RuntimeException translateUniqueConstraint(String constraint, DataIntegrityViolationException failure) {
        return switch (constraint) {
            case "uq_players_display_name_ci" -> new DomainException(
                    Code.DUPLICATE_NAME, "displayName", "Ya existe un jugador con ese alias.", failure);
            case "uq_factions_name_ci", "uq_game_maps_name_ci" -> new DomainException(
                    Code.DUPLICATE_NAME, "name", "Ya existe un elemento con ese nombre en el catálogo.", failure);
            case "factions_code_key", "game_maps_code_key" -> new DomainException(
                    Code.DUPLICATE_CODE, "code", "Ya existe un elemento con ese código en el catálogo.", failure);
            case null, default -> failure;
        };
    }
}
