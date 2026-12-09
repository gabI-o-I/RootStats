package com.rootchronicles.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiProblem(String type, String title, int status, String detail, String instance,
                         String code, List<FieldError> errors, String requestId) {
    public record FieldError(String field, String code, String message) {
    }

    public static ApiProblem of(HttpServletRequest request, HttpStatus status, String code,
                                String detail, List<FieldError> errors) {
        return new ApiProblem("about:blank", status.getReasonPhrase(), status.value(), detail,
                request.getRequestURI(), code, errors, request.getRequestId());
    }

    public static void write(ObjectMapper mapper, HttpServletRequest request, HttpServletResponse response,
                             HttpStatus status, String code, String detail) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), of(request, status, code, detail, List.of()));
    }
}
