package com.covoiturage.covoiturage_api.config;

import com.covoiturage.covoiturage_api.exception.ApiErrorResponse;
import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
@Component
@Slf4j
public class SecurityErrorHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {
    private final ObjectMapper objectMapper;

    public SecurityErrorHandlers(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException exception) throws IOException {
        log.warn("security_event=authentication_required endpoint={} http_status=401", request.getRequestURI());
        writeError(response, request, HttpStatus.UNAUTHORIZED,
                "UNAUTHORIZED", "Authentification requise ou token invalide.");
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       org.springframework.security.access.AccessDeniedException exception) throws IOException {
        log.warn("security_event=access_denied endpoint={} http_status=403", request.getRequestURI());
        writeError(response, request, HttpStatus.FORBIDDEN,
                "ACCESS_DENIED", "Vous n'êtes pas autorisé à effectuer cette action.");
    }

    private void writeError(HttpServletResponse response, HttpServletRequest request,
                            HttpStatus status, String type, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), new ApiErrorResponse(
                java.time.Instant.now(), status.value(), type, message, request.getRequestURI()));
    }
}
