package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.exception.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

@ExtendWith(MockitoExtension.class)
class GlobalExceptionHandlerUnitTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-19T12:00:00Z");

    @Mock
    private HttpServletRequest request;

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler(Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
    }

    @Test
    void shouldReturnNotFoundProblemDetail_whenResourceNotFoundExceptionIsThrown() {
        // Given
        when(request.getRequestURI()).thenReturn("/api/v1/media/42");
        final ResourceNotFoundException exception = new ResourceNotFoundException("Media item 42 not found");

        // When
        final ProblemDetail problem = handler.handleResourceNotFound(exception, request);

        // Then
        assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(problem.getTitle()).isEqualTo("Resource Not Found");
        assertThat(problem.getDetail()).isEqualTo("Media item 42 not found");
        assertThat(problem.getType()).isEqualTo(URI.create("https://locaflix.dev/problems/not-found"));
        assertThat(problem.getInstance()).isEqualTo(URI.create("/api/v1/media/42"));
        assertThat(problem.getProperties()).containsEntry("timestamp", FIXED_INSTANT);
    }

    @Test
    void shouldMaskInternalExceptionMessage_whenUnexpectedExceptionOccurs() {
        // Given
        when(request.getRequestURI()).thenReturn("/api/v1/media/42/stream");
        final RuntimeException sensitiveException = new RuntimeException("SQLite error at C:\\secret\\path\\locaflix.db");

        // When
        final ProblemDetail problem = handler.handleUnexpectedError(sensitiveException, request);

        // Then
        assertThat(problem.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
        assertThat(problem.getTitle()).isEqualTo("Internal Server Error");
        assertThat(problem.getDetail()).isEqualTo("An unexpected internal server error occurred.");
        assertThat(problem.getDetail()).doesNotContain("secret").doesNotContain("locaflix.db");
        assertThat(problem.getProperties()).containsEntry("timestamp", FIXED_INSTANT);
    }
}
