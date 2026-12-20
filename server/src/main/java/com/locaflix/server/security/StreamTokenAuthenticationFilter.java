package com.locaflix.server.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

@Slf4j
@RequiredArgsConstructor
public class StreamTokenAuthenticationFilter extends OncePerRequestFilter {

    public static final String STREAM_TOKEN_PARAM = "streamToken";

    private static final Pattern ALLOWED_STREAM_PATH_PATTERN = Pattern.compile(
            "^/api/v1/media/(\\d+)/(?:stream|hls/.+|subtitles/.+|artwork/.+|storyboard\\.(?:vtt|jpg))$");

    private final StreamTokenService streamTokenService;

    @Override
    protected void doFilterInternal(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final FilterChain filterChain) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null
                && (HttpMethod.GET.matches(request.getMethod()) || HttpMethod.HEAD.matches(request.getMethod()))) {
            final String streamToken = request.getParameter(STREAM_TOKEN_PARAM);
            if (streamToken != null && !streamToken.isBlank()) {
                final Matcher matcher = ALLOWED_STREAM_PATH_PATTERN.matcher(request.getRequestURI());
                if (matcher.matches()) {
                    final Long requestedMediaId = Long.parseLong(matcher.group(1));
                    final StreamTokenValidationResult validation =
                            streamTokenService.validate(streamToken, requestedMediaId);
                    switch (validation) {
                        case StreamTokenValidationResult.Valid(final var userId, _, _) -> {
                            final var principal = new LocaflixUserPrincipal(
                                    userId, "stream-user-" + userId, "Stream Session", "STREAM");
                            final var authentication = new UsernamePasswordAuthenticationToken(
                                    principal, null, List.of(new SimpleGrantedAuthority("ROLE_STREAM")));
                            SecurityContextHolder.getContext().setAuthentication(authentication);
                        }
                        case StreamTokenValidationResult.Invalid(final var reason) ->
                                log.debug("Rejected streamToken on path={}: {}", request.getRequestURI(), reason);
                    }
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}
