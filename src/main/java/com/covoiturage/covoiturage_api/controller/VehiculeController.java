package com.covoiturage.covoiturage_api.controller;

import com.covoiturage.covoiturage_api.dto.request.VehiculeRequest;
import com.covoiturage.covoiturage_api.dto.response.VehiculeResponse;
import com.covoiturage.covoiturage_api.service.VehiculeService;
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
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Véhicules", description = "Gestion des véhicules des conducteurs")
public class VehiculeController {

    private final VehiculeService vehiculeService;

    @PostMapping("/vehicules")
    @Operation(summary = "Ajouter un véhicule à un conducteur")
    @PreAuthorize("hasRole('CONDUCTEUR')")
    public ResponseEntity<VehiculeResponse> ajouterVehicule(
            @AuthenticationPrincipal Utilisateur utilisateur,
            @Valid @RequestBody VehiculeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehiculeService.ajouterVehicule(utilisateur, request));
    }

    @PutMapping("/vehicules/{id}")
    @Operation(summary = "Modifier les informations d'un véhicule")
    @PreAuthorize("hasRole('CONDUCTEUR')")
    public ResponseEntity<VehiculeResponse> modifierVehicule(
            @PathVariable Long id,
            @AuthenticationPrincipal Utilisateur utilisateur,
            @Valid @RequestBody VehiculeRequest request) {
        return ResponseEntity.ok(vehiculeService.modifierVehicule(id, utilisateur, request));
    }

    @GetMapping("/vehicules/{id}")
    @Operation(summary = "Consulter un véhicule")
    @PreAuthorize("hasRole('CONDUCTEUR')")
    public ResponseEntity<VehiculeResponse> consulterVehicule(
            @PathVariable Long id,
            @AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(vehiculeService.consulterVehicule(id, utilisateur));
    }

    @GetMapping("/conducteurs/me/vehicules")
    @Operation(summary = "Lister les véhicules d'un conducteur")
    @PreAuthorize("hasRole('CONDUCTEUR')")
    public ResponseEntity<List<VehiculeResponse>> listerVehiculesConducteur(
            @AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(vehiculeService.listerVehiculesConducteur(utilisateur));
    }

    @DeleteMapping("/vehicules/{id}")
    @Operation(summary = "Supprimer un véhicule non associé à un trajet")
    @PreAuthorize("hasRole('CONDUCTEUR')")
    public ResponseEntity<Void> supprimerVehicule(
            @PathVariable Long id,
            @AuthenticationPrincipal Utilisateur utilisateur) {
        vehiculeService.supprimerVehicule(id, utilisateur);
        return ResponseEntity.noContent().build();
    }
}