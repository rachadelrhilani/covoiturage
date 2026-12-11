package com.covoiturage.covoiturage_api.controller;

import com.covoiturage.covoiturage_api.dto.request.PassagerRequest;
import com.covoiturage.covoiturage_api.dto.response.PassagerResponse;
import com.covoiturage.covoiturage_api.dto.response.ReservationResponse;
import com.covoiturage.covoiturage_api.service.PassagerService;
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
@RequestMapping("/api/passagers")
@RequiredArgsConstructor
@Tag(name = "Passagers", description = "Gestion des profils passagers et historique de réservations")
public class PassagerController {

    private final PassagerService passagerService;

    @PostMapping
    @Operation(summary = "Créer un profil passager")
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<PassagerResponse> creerPassager(
            @AuthenticationPrincipal Utilisateur utilisateur,
            @Valid @RequestBody PassagerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(passagerService.creerPassager(utilisateur, request));
    }

    @GetMapping
    @Operation(summary = "Lister tous les passagers")
    public ResponseEntity<List<PassagerResponse>> listerPassagers() {
        return ResponseEntity.ok(passagerService.listerPassagers());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter le profil d'un passager")
    public ResponseEntity<PassagerResponse> consulterPassager(@PathVariable Long id) {
        return ResponseEntity.ok(passagerService.consulterPassager(id));
    }

    @PutMapping("/me")
    @Operation(summary = "Modifier les informations d'un passager")
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<PassagerResponse> modifierPassager(
            @AuthenticationPrincipal Utilisateur utilisateur,
            @Valid @RequestBody PassagerRequest request) {
        return ResponseEntity.ok(passagerService.modifierPassager(utilisateur, request));
    }

    @GetMapping("/recherche")
    @Operation(summary = "Rechercher un passager par email")
    public ResponseEntity<PassagerResponse> rechercherParEmail(@RequestParam String email) {
        return ResponseEntity.ok(passagerService.rechercherParEmail(email));
    }

    @GetMapping("/me/reservations")
    @Operation(summary = "Consulter l'historique des réservations d'un passager")
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<List<ReservationResponse>> consulterHistoriqueReservations(
            @AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(passagerService.consulterHistoriqueReservations(utilisateur));
    }
}