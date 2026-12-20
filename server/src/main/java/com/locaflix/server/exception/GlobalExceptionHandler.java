package com.locaflix.server.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private static final String PROBLEM_TYPE_PREFIX = "https://locaflix.dev/problems/";
    private static final String PROPERTY_TIMESTAMP = "timestamp";
    private static final String GENERIC_INTERNAL_ERROR_DETAIL = "An unexpected internal server error occurred.";

    private final Clock clock;

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(
            final InvalidCredentialsException ex,
            final HttpServletRequest request) {
        log.debug("Authentication failed at path={}: {}", request.getRequestURI(), ex.getMessage());
        return buildProblemDetail(HttpStatus.UNAUTHORIZED, "Unauthorized", ex.getMessage(), "unauthorized", request);
    }

    @ExceptionHandler(DevicePairingExpiredException.class)
    public ProblemDetail handlePairingExpired(
            final DevicePairingExpiredException ex,
            final HttpServletRequest request) {
        log.debug("Device pairing code expired at path={}: {}", request.getRequestURI(), ex.getMessage());
        return buildProblemDetail(HttpStatus.GONE, "Pairing Code Expired", ex.getMessage(), "pairing-expired", request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFound(
            final ResourceNotFoundException ex,
            final HttpServletRequest request) {
        log.debug("Resource not found at path={}: {}", request.getRequestURI(), ex.getMessage());
        return buildProblemDetail(HttpStatus.NOT_FOUND, "Resource Not Found", ex.getMessage(), "not-found", request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail handleNoResourceFound(
            final NoResourceFoundException ex,
            final HttpServletRequest request) {
        log.debug("Endpoint not found at path={}", request.getRequestURI());
        return buildProblemDetail(
                HttpStatus.NOT_FOUND,
                "Endpoint Not Found",
                "The requested endpoint does not exist.",
                "endpoint-not-found",
                request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationError(
            final MethodArgumentNotValidException ex,
            final HttpServletRequest request) {
        final String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        log.debug("Validation failed at path={}: {}", request.getRequestURI(), detail);
        return buildProblemDetail(HttpStatus.BAD_REQUEST, "Validation Failed", detail, "validation-error", request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraintViolation(
            final ConstraintViolationException ex,
            final HttpServletRequest request) {
        final String detail = ex.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .collect(Collectors.joining("; "));
        log.debug("Constraint violation at path={}: {}", request.getRequestURI(), detail);
        return buildProblemDetail(HttpStatus.BAD_REQUEST, "Validation Failed", detail, "validation-error", request);
    }

    @ExceptionHandler(RangeNotSatisfiableException.class)
    public ResponseEntity<ProblemDetail> handleRangeNotSatisfiable(
            final RangeNotSatisfiableException ex,
            final HttpServletRequest request) {
        log.debug("Invalid byte range at path={}: {}", request.getRequestURI(), ex.getMessage());
        final ProblemDetail problem = buildProblemDetail(
                HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE,
                "Requested Range Not Satisfiable",
                ex.getMessage(),
                "range-not-satisfiable",
                request);
        return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE)
                .header(HttpHeaders.CONTENT_RANGE, "bytes */" + ex.getContentLength())
                .body(problem);
    }

    @ExceptionHandler(TranscodeException.class)
    public ProblemDetail handleTranscodeError(
            final TranscodeException ex,
            final HttpServletRequest request) {
        log.warn("Transcoding failure at path={}: {}", request.getRequestURI(), ex.getMessage());
        return buildProblemDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Transcoding Unavailable",
                ex.getMessage(),
                "transcode-error",
                request);
    }

    @ExceptionHandler(InviteInvalidException.class)
    public ProblemDetail handleInviteInvalid(
            final InviteInvalidException ex,
            final HttpServletRequest request) {
        log.debug("Invalid invite at path={}: {}", request.getRequestURI(), ex.getMessage());
        return buildProblemDetail(HttpStatus.GONE, "Invite Invalid", ex.getMessage(), "invite-invalid", request);
    }

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflict(
            final ConflictException ex,
            final HttpServletRequest request) {
        log.debug("Conflict at path={}: {}", request.getRequestURI(), ex.getMessage());
        return buildProblemDetail(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), "conflict", request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(
            final AccessDeniedException ex,
            final HttpServletRequest request) {
        log.debug("Access denied at path={}: {}", request.getRequestURI(), ex.getMessage());
        final String detail = (ex.getMessage() != null && !ex.getMessage().isBlank())
                ? ex.getMessage()
                : "Administrator privileges are required to access this resource.";
        return buildProblemDetail(
                HttpStatus.FORBIDDEN,
                "Forbidden",
                detail,
                "forbidden",
                request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(
            final IllegalArgumentException ex,
            final HttpServletRequest request) {
        log.debug("Invalid argument at path={}: {}", request.getRequestURI(), ex.getMessage());
        return buildProblemDetail(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage(), "bad-request", request);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpectedError(
            final Exception ex,
            final HttpServletRequest request) {
        log.error("Unhandled exception at path={}", request.getRequestURI(), ex);
        return buildProblemDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal Server Error",
                GENERIC_INTERNAL_ERROR_DETAIL,
                "internal-error",
                request);
    }

    private ProblemDetail buildProblemDetail(
            final HttpStatus status,
            final String title,
            final String detail,
            final String problemSlug,
            final HttpServletRequest request) {
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create(PROBLEM_TYPE_PREFIX + problemSlug));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty(PROPERTY_TIMESTAMP, Instant.now(clock));
        return problem;
    }
}
