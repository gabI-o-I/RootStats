package com.rootchronicles.common.pagination;

import com.rootchronicles.common.error.DomainException;
import com.rootchronicles.common.error.DomainException.Code;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

public final class PaginationPolicy {
    private PaginationPolicy() {
    }

    public static PageRequest pageRequest(int page, int size, Sort sort) {
        if (size < 1 || size > 100) {
            throw new DomainException(Code.INVALID_INPUT, "size", "Indica entre 1 y 100 elementos por página.");
        }
        if (page < 0 || (long) page * size > Integer.MAX_VALUE) {
            throw new DomainException(Code.INVALID_INPUT, "page", "La página solicitada está fuera del rango admitido.");
        }
        return PageRequest.of(page, size, sort);
    }
}
