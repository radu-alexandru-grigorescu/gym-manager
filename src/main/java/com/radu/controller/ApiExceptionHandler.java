package com.radu.controller;

import java.util.Collections;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.radu.assistant.model.AssistantUnavailableException;
import com.radu.exception.BadResourceException;
import com.radu.exception.ResourceAlreadyExistsException;
import com.radu.exception.ResourceInUseException;
import com.radu.exception.ResourceNotFoundException;

/**
 * Turns exceptions into JSON errors ({ "message": ... }) for the /api controllers.
 * Spring MVC's own exceptions (bad JSON, failed @Valid, wrong method...) keep their usual status codes.
 * Unexpected errors are logged and answered with a generic message, so internals don't leak to the client.
 */
@RestControllerAdvice(basePackageClasses = ApiExceptionHandler.class)
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private final Logger log = LoggerFactory.getLogger(this.getClass());

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Object> notFound(ResourceNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(BadResourceException.class)
    public ResponseEntity<Object> badRequest(BadResourceException ex) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler({ ResourceAlreadyExistsException.class, ResourceInUseException.class })
    public ResponseEntity<Object> conflict(Exception ex) {
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    /** The AI model isn't running or failed; the rest of the app keeps working. */
    @ExceptionHandler(AssistantUnavailableException.class)
    public ResponseEntity<Object> assistantUnavailable(AssistantUnavailableException ex) {
        log.warn("Assistant unavailable: {}", ex.getMessage());
        return error(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    /** Thrown by @PreAuthorize; without this it would end up in the generic 500 handler. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> forbidden(AccessDeniedException ex) {
        return error(HttpStatus.FORBIDDEN, "You are not allowed to do this");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> unexpected(Exception ex) {
        log.error("Unexpected API error", ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error");
    }

    /** Failed @Valid: lists the fields, e.g. "email: must be a well-formed email address". */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return error(HttpStatus.BAD_REQUEST, "Invalid data: " + message);
    }

    /** Body for Spring MVC's own exceptions. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, @Nullable Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            log.error("API error", ex);
        }
        HttpStatus known = HttpStatus.resolve(status.value());
        String message = known != null ? known.getReasonPhrase() : "Error " + status.value();
        return ResponseEntity.status(status).headers(headers)
                .body(Collections.singletonMap("message", message));
    }

    private static ResponseEntity<Object> error(HttpStatus status, String message) {
        Map<String, String> body = Collections.singletonMap("message",
                message != null ? message : status.getReasonPhrase());
        return ResponseEntity.status(status).body(body);
    }
}
