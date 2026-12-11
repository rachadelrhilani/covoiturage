package com.covoiturage.covoiturage_api.controller;

import com.covoiturage.covoiturage_api.dto.request.ReservationRequest;
import com.covoiturage.covoiturage_api.dto.response.ReservationResponse;
import com.covoiturage.covoiturage_api.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import com.covoiturage.covoiturage_api.entity.Utilisateur;

import java.util.List;

@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
@Tag(name = "Réservations", description = "Création, consultation et annulation des réservations")
public class ReservationController {

    private final ReservationService reservationService;

    @PostMapping
    @Operation(summary = "Réserver une ou plusieurs places sur un trajet")
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<ReservationResponse> reserverPlaces(
            @AuthenticationPrincipal Utilisateur utilisateur,
            @Valid @RequestBody ReservationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reservationService.reserverPlaces(utilisateur, request));
    }

    @GetMapping("/me")
    @Operation(summary = "Consulter les réservations d'un passager")
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<List<ReservationResponse>> mesReservations(
            @AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(reservationService.mesReservations(utilisateur));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une réservation appartenant au passager authentifié")
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<ReservationResponse> consulterReservation(
            @PathVariable Long id,
            @AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(reservationService.consulterReservation(id, utilisateur));
    }

    @PatchMapping("/{id}/annuler")
    @Operation(summary = "Annuler une réservation (jusqu'à 24h avant le départ)")
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<ReservationResponse> annulerReservation(
            @PathVariable Long id,
            @AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(reservationService.annulerReservation(id, utilisateur));
    }
}