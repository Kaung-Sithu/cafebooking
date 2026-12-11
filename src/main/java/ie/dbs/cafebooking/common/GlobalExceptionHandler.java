package ie.dbs.cafebooking.common;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.UUID;

/**
 * Converts exceptions thrown by any controller into friendly error pages,
 * and logs them. Users never see a stack trace.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ModelAndView handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        log.info("404 for {}: {}", request.getRequestURI(), ex.getMessage());
        return errorPage("error/404", HttpStatus.NOT_FOUND, "The record you asked for does not exist.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ModelAndView handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        log.info("404 for {}", request.getRequestURI());
        return errorPage("error/404", HttpStatus.NOT_FOUND, "That page does not exist.");
    }

    /** e.g. /bookings/abc/edit, or ?date=not-a-date */
    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ModelAndView handleBadRequest(Exception ex, HttpServletRequest request) {
        log.info("400 for {}: {}", request.getRequestURI(), ex.getMessage());
        return errorPage("error/4xx", HttpStatus.BAD_REQUEST, "The request was not valid.");
    }

    /** Thrown by @PreAuthorize when a STAFF user tries an ADMIN-only action. */
    @ExceptionHandler(AccessDeniedException.class)
    public ModelAndView handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("Access denied to {} {} for user '{}'", request.getMethod(), request.getRequestURI(),
                request.getRemoteUser());
        return errorPage("error/403", HttpStatus.FORBIDDEN, "You do not have permission to do that.");
    }

    /** Anything unexpected: log the full stack trace with a reference the user can quote. */
    @ExceptionHandler(Exception.class)
    public ModelAndView handleUnexpected(Exception ex, HttpServletRequest request) {
        // Spring's own web exceptions (e.g. 405 Method Not Allowed) already carry the right status.
        if (ex instanceof ErrorResponse errorResponse && errorResponse.getStatusCode().is4xxClientError()) {
            log.info("{} for {}: {}", errorResponse.getStatusCode().value(), request.getRequestURI(), ex.getMessage());
            ModelAndView mav = new ModelAndView("error/4xx");
            mav.setStatus(errorResponse.getStatusCode());
            mav.addObject("status", errorResponse.getStatusCode().value());
            mav.addObject("message", "The request was not valid.");
            return mav;
        }
        String reference = UUID.randomUUID().toString().substring(0, 8);
        log.error("Unexpected error [ref {}] on {} {}", reference, request.getMethod(), request.getRequestURI(), ex);
        ModelAndView mav = errorPage("error/500", HttpStatus.INTERNAL_SERVER_ERROR,
                "Something went wrong on our side.");
        mav.addObject("reference", reference);
        return mav;
    }

    private ModelAndView errorPage(String view, HttpStatus status, String message) {
        ModelAndView mav = new ModelAndView(view);
        mav.setStatus(status);
        mav.addObject("status", status.value());
        mav.addObject("message", message);
        return mav;
    }
}
