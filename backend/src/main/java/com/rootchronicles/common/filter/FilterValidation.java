package com.rootchronicles.common.filter;

import com.rootchronicles.common.error.DomainException;
import com.rootchronicles.common.error.DomainException.Code;

import java.time.LocalDate;

public final class FilterValidation {
    private FilterValidation() {
    }

    public static void validateDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new DomainException(Code.INVALID_FILTER, "to", "La fecha final debe ser igual o posterior a la inicial.");
        }
    }

    public static void validatePositiveId(Long id, String field) {
        if (id != null && id <= 0) {
            throw new DomainException(Code.INVALID_FILTER, field, "Selecciona un identificador positivo.");
        }
    }
}
