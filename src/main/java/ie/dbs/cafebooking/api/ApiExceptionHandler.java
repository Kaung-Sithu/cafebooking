package ie.dbs.cafebooking.api;

import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.common.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Error handling for the JSON API only (controllers in the api package).
 * Runs before GlobalExceptionHandler (which returns HTML pages), so API
 * clients always get JSON with the correct status code:
 *   400 bad input / business rule, 403 not allowed, 404 not found, 500 unexpected.
 */
@RestControllerAdvice(basePackages = "ie.dbs.cafebooking.api")
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> notFound(ResourceNotFoundException ex) {
        return body(HttpStatus.NOT_FOUND, ex.getMessage(), null);
    }

    /** Business rules, e.g. table already booked, unknown customerId. */
    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<Map<String, Object>> businessRule(BusinessRuleException ex) {
        Map<String, String> fields = ex.hasField() ? Map.of(ex.getField(), ex.getMessage()) : null;
        return body(HttpStatus.BAD_REQUEST, ex.getMessage(), fields);
    }

    /** @Valid failed on the request body. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> invalidBody(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        return body(HttpStatus.BAD_REQUEST, "Validation failed", fields);
    }

    /** Malformed JSON, or a value of the wrong type (e.g. "startTime": "lunch"). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> unreadable(HttpMessageNotReadableException ex) {
        return body(HttpStatus.BAD_REQUEST,
                "Request body is not valid JSON or a value has the wrong format "
                        + "(dates yyyy-MM-dd, times HH:mm, numbers without quotes)", null);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<Map<String, Object>> badParameter(Exception ex) {
        return body(HttpStatus.BAD_REQUEST, "Invalid or missing parameter: " + ex.getMessage(), null);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> forbidden(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("API access denied: {} {} for '{}'", request.getMethod(), request.getRequestURI(), request.getRemoteUser());
        return body(HttpStatus.FORBIDDEN, "You do not have permission to do that", null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> unexpected(Exception ex, HttpServletRequest request) {
        // Spring's own client errors (405 wrong method, 415 wrong content type...) keep their status.
        if (ex instanceof ErrorResponse errorResponse && errorResponse.getStatusCode().is4xxClientError()) {
            return body(HttpStatus.valueOf(errorResponse.getStatusCode().value()), ex.getMessage(), null);
        }
        String reference = UUID.randomUUID().toString().substring(0, 8);
        log.error("Unexpected API error [ref {}] on {} {}", reference, request.getMethod(), request.getRequestURI(), ex);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error (reference " + reference + ")", null);
    }

    private ResponseEntity<Map<String, Object>> body(HttpStatus status, String message, Map<String, String> fields) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status.value());
        body.put("error", message);
        if (fields != null && !fields.isEmpty()) {
            body.put("fieldErrors", fields);
        }
        return ResponseEntity.status(status).body(body);
    }
}
