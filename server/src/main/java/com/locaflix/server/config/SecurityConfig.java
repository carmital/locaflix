package com.locaflix.server.config;

import com.locaflix.server.controller.LocaflixHeaders;
import com.locaflix.server.security.CorsPnaFilter;
import com.locaflix.server.security.JwtAuthenticationFilter;
import com.locaflix.server.security.JwtTokenProvider;
import com.locaflix.server.security.LoginRateLimitFilter;
import com.locaflix.server.security.StreamTokenAuthenticationFilter;
import com.locaflix.server.security.StreamTokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private static final long CORS_MAX_AGE_SECONDS = 3600L;

    private final LocaflixSecurityProperties securityProperties;
    private final JwtTokenProvider jwtTokenProvider;
    private final StreamTokenService streamTokenService;
    private final Clock clock;
    private final ObjectMapper objectMapper;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public LoginRateLimitFilter loginRateLimitFilter() {
        return new LoginRateLimitFilter(securityProperties, clock, objectMapper);
    }

    @Bean
    public FilterRegistrationBean<LoginRateLimitFilter> disableLoginRateLimitServletRegistration(
            final LoginRateLimitFilter filter) {
        final FilterRegistrationBean<LoginRateLimitFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        final CorsConfiguration configuration = new CorsConfiguration();
        if (!securityProperties.allowedOrigins().isEmpty()) {
            configuration.setAllowedOrigins(securityProperties.allowedOrigins());
        }
        if (!securityProperties.allowedOriginPatterns().isEmpty()) {
            configuration.setAllowedOriginPatterns(securityProperties.allowedOriginPatterns());
        }
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "HEAD", "OPTIONS"));
        configuration.setAllowedHeaders(List.of(
                HttpHeaders.AUTHORIZATION,
                HttpHeaders.CONTENT_TYPE,
                HttpHeaders.RANGE,
                LocaflixHeaders.HEADER_CLIENT_PLATFORM,
                LocaflixHeaders.HEADER_NETWORK_MODE,
                LocaflixHeaders.HEADER_USER_ID,
                CorsPnaFilter.HEADER_REQUEST_PRIVATE_NETWORK));
        configuration.setExposedHeaders(List.of(
                HttpHeaders.ACCEPT_RANGES,
                HttpHeaders.CONTENT_RANGE,
                HttpHeaders.CONTENT_LENGTH,
                HttpHeaders.RETRY_AFTER));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(CORS_MAX_AGE_SECONDS);

        final UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            final HttpSecurity http,
            final LoginRateLimitFilter loginRateLimitFilter,
            final CorsConfigurationSource corsConfigurationSource) throws Exception {
        final CorsPnaFilter corsPnaFilter = new CorsPnaFilter();
        final JwtAuthenticationFilter jwtAuthenticationFilter = new JwtAuthenticationFilter(jwtTokenProvider);
        final StreamTokenAuthenticationFilter streamTokenFilter = new StreamTokenAuthenticationFilter(streamTokenService);

        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(this::writeUnauthorizedProblem)
                        .accessDeniedHandler(this::writeForbiddenProblem))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/health",
                                "/api/v1/openapi.json",
                                "/api/v1/auth/sso/providers",
                                "/api/v1/auth/invites/*").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/login",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/device-code",
                                "/api/v1/auth/device-poll",
                                "/api/v1/auth/sso/callback",
                                "/api/v1/auth/signup-with-invite").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/**").authenticated()
                        .anyRequest().permitAll())
                .addFilterBefore(corsPnaFilter, CorsFilter.class)
                .addFilterBefore(loginRateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(streamTokenFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    private void writeUnauthorizedProblem(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Exception authException) throws IOException {
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED,
                "Authentication required to access this resource.");
        problem.setTitle("Unauthorized");
        problem.setType(URI.create("https://locaflix.dev/problems/unauthorized"));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now(clock));

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }

    private void writeForbiddenProblem(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Exception accessDeniedException) throws IOException {
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN,
                "Administrator privileges are required to access this resource.");
        problem.setTitle("Forbidden");
        problem.setType(URI.create("https://locaflix.dev/problems/forbidden"));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now(clock));

        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
