package com.covoiturage.covoiturage_api.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.stream.Collectors;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        log.warn("Ressource introuvable [{}] : {}", request.getRequestURI(), ex.getMessage());
        return buildProblemDetail(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", ex.getMessage(), request);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiErrorResponse> handleBusinessRule(BusinessRuleException ex, HttpServletRequest request) {
        log.warn("Règle métier refusée [{}] : {}", request.getRequestURI(), ex.getMessage());
        return buildProblemDetail(HttpStatus.CONFLICT, "BUSINESS_RULE_VIOLATION", ex.getMessage(), request);
    }

    @ExceptionHandler(AccessDeniedActionException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedActionException ex, HttpServletRequest request) {
        log.warn("Action non autorisée [{}] : {}", request.getRequestURI(), ex.getMessage());
        return buildProblemDetail(HttpStatus.FORBIDDEN, "ACCESS_DENIED", ex.getMessage(), request);
    }

    @ExceptionHandler({BadRequestException.class, IllegalArgumentException.class})
    public ResponseEntity<ApiErrorResponse> handleBadRequest(RuntimeException ex, HttpServletRequest request) {
        log.warn("Requête invalide [{}] : {}", request.getRequestURI(), ex.getMessage());
        return buildProblemDetail(HttpStatus.BAD_REQUEST, "BAD_REQUEST", ex.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidationErrors(MethodArgumentNotValidException ex, HttpServletRequest request) {
        String errors = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining(", "));
        log.warn("Erreur de validation [{}] : {}", request.getRequestURI(), errors);
        return buildProblemDetail(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", errors, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableMessage(HttpMessageNotReadableException ex,
                                                                    HttpServletRequest request) {
        log.warn("Corps de requête illisible [{}]", request.getRequestURI());
        return buildProblemDetail(HttpStatus.BAD_REQUEST, "BAD_REQUEST",
                "Le corps de la requête est invalide.", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Contrainte d'unicité violée [{}]", request.getRequestURI());
        return buildProblemDetail(HttpStatus.CONFLICT, "DATA_INTEGRITY_VIOLATION",
                "Une donnée unique (email, numéro de permis ou immatriculation) existe déjà.", request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleSecurityAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("Accès refusé [{}]", request.getRequestURI());
        return buildProblemDetail(HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                "Vous n'êtes pas autorisé à effectuer cette action.", request);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiErrorResponse> handleResponseStatus(ResponseStatusException ex,
                                                                 HttpServletRequest request) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String message = ex.getReason() == null ? status.getReasonPhrase() : ex.getReason();
        log.warn("Erreur HTTP {} [{}]", status.value(), request.getRequestURI());
        return buildProblemDetail(status, status.name(), message, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGenericException(Exception ex, HttpServletRequest request) {
        log.error("Erreur interne sur [{}] : ", request.getRequestURI(), ex);
        return buildProblemDetail(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR",
                "Une erreur interne inattendue s'est produite.", request);
    }

    private ResponseEntity<ApiErrorResponse> buildProblemDetail(HttpStatus status, String errorType, String message,
                                                                 HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                Instant.now(), status.value(), errorType, message, request.getRequestURI()));
    }
}