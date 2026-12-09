package com.rootchronicles.common.error;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ApiProblem> handleDomainException(DomainException failure, HttpServletRequest request) {
        var status = switch (failure.getCode()) {
            case INVALID_INPUT, INVALID_FILTER -> HttpStatus.BAD_REQUEST;
            case DUPLICATE_NAME, DUPLICATE_CODE, GAME_VOIDED, VERSION_CONFLICT -> HttpStatus.CONFLICT;
            case PLAYER_NOT_FOUND, CATALOG_ITEM_NOT_FOUND, GAME_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case INVALID_GAME -> HttpStatus.UNPROCESSABLE_ENTITY;
            case ACCESS_DENIED -> HttpStatus.FORBIDDEN;
        };
        var code = failure.getCode().name();
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(ApiProblem.of(request, status, code, failure.getMessage(), failure.getErrors()));
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, jakarta.persistence.OptimisticLockException.class})
    public ResponseEntity<ApiProblem> handleConcurrentWrite(HttpServletRequest request) {
        return handleDomainException(new DomainException(DomainException.Code.VERSION_CONFLICT, "version",
                "La partida cambió desde que se abrió. Consulta la versión actual."), request);
    }
}
