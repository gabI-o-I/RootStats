package com.rootchronicles.common.error;

public class DomainException extends RuntimeException {
    public enum Code {
        INVALID_INPUT,
        DUPLICATE_NAME,
        DUPLICATE_CODE,
        PLAYER_NOT_FOUND,
        CATALOG_ITEM_NOT_FOUND
    }

    private final Code code;
    private final String field;

    public DomainException(Code code, String field, String message) {
        this(code, field, message, null);
    }

    public DomainException(Code code, String field, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.field = field;
    }

    public Code getCode() {
        return code;
    }

    public String getField() {
        return field;
    }
}
