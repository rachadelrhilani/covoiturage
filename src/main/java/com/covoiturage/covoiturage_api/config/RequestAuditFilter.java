package com.covoiturage.covoiturage_api.config;

import com.covoiturage.covoiturage_api.entity.Utilisateur;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.env.Environment;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
public class RequestAuditFilter extends OncePerRequestFilter {

    private final Environment environment;

    public RequestAuditFilter(Environment environment) {
        this.environment = environment;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        long startTime = System.nanoTime();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication == null ? null : authentication.getPrincipal();
        Utilisateur user = principal instanceof Utilisateur authenticatedUser ? authenticatedUser : null;

        MDC.put("environment", environment.getProperty("app.environment", "local"));
        MDC.put("user_id", user == null ? "anonymous" : String.valueOf(user.getId()));
        MDC.put("role", user == null ? "anonymous" : user.getRole().name());
        MDC.put("endpoint", request.getRequestURI());
        MDC.put("http_method", request.getMethod());

        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.put("http_status", String.valueOf(response.getStatus()));
            MDC.put("duration_ms", String.valueOf((System.nanoTime() - startTime) / 1_000_000));
            log.info("http_request");
            MDC.remove("environment");
            MDC.remove("user_id");
            MDC.remove("role");
            MDC.remove("endpoint");
            MDC.remove("http_method");
            MDC.remove("http_status");
            MDC.remove("duration_ms");
        }
    }
}