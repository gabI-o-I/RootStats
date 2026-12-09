package com.rootchronicles.common.error;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ApiProblem> handleDomainException(DomainException failure, HttpServletRequest request) {
        var status = switch (failure.getCode()) {
            case INVALID_INPUT -> HttpStatus.BAD_REQUEST;
            case DUPLICATE_NAME, DUPLICATE_CODE -> HttpStatus.CONFLICT;
            case PLAYER_NOT_FOUND, CATALOG_ITEM_NOT_FOUND -> HttpStatus.NOT_FOUND;
        };
        var code = failure.getCode().name();
        var errors = List.of(new ApiProblem.FieldError(failure.getField(), code, failure.getMessage()));
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(ApiProblem.of(request, status, code, failure.getMessage(), errors));
    }
}
