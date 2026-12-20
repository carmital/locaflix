package com.locaflix.server.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

public class CorsPnaFilter extends OncePerRequestFilter {

    public static final String HEADER_REQUEST_PRIVATE_NETWORK = "Access-Control-Request-Private-Network";
    public static final String HEADER_ALLOW_PRIVATE_NETWORK = "Access-Control-Allow-Private-Network";

    @Override
    protected void doFilterInternal(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final FilterChain filterChain) throws ServletException, IOException {
        final String pnaRequest = request.getHeader(HEADER_REQUEST_PRIVATE_NETWORK);
        if ("true".equalsIgnoreCase(pnaRequest)) {
            response.setHeader(HEADER_ALLOW_PRIVATE_NETWORK, "true");
        }
        filterChain.doFilter(request, response);
    }
}
