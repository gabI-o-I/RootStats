package com.rootchronicles.common.error;

import java.util.List;

public class DomainException extends RuntimeException {
    public enum Code {
        INVALID_INPUT,
        INVALID_FILTER,
        DUPLICATE_NAME,
        DUPLICATE_CODE,
        PLAYER_NOT_FOUND,
        CATALOG_ITEM_NOT_FOUND,
        GAME_NOT_FOUND,
        INVALID_GAME,
        GAME_VOIDED,
        VERSION_CONFLICT,
        ACCESS_DENIED
    }

    private final Code code;
    private final String field;
    private final List<ApiProblem.FieldError> errors;

    public DomainException(Code code, String field, String message) {
        this(code, field, message, null);
    }

    public DomainException(Code code, String field, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.field = field;
        this.errors = List.of(new ApiProblem.FieldError(field, code.name(), message));
    }

    public DomainException(Code code, String message, List<ApiProblem.FieldError> errors) {
        super(message);
        this.code = code;
        this.field = errors.isEmpty() ? null : errors.getFirst().field();
        this.errors = List.copyOf(errors);
    }

    public List<ApiProblem.FieldError> getErrors() {
        return errors;
    }

    public Code getCode() {
        return code;
    }

    public String getField() {
        return field;
    }
}
