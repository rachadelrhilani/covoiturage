package com.covoiturage.covoiturage_api.paiement.controller;

import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementRequest;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementResponse;
import com.covoiturage.covoiturage_api.paiement.service.PaiementService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/paiements")
@RequiredArgsConstructor
public class PaiementController {

    private final PaiementService paiementService;

    @PostMapping
    @Operation(summary = "Payer une réservation confirmée par carte ou en espèces")
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<PaiementResponse> payer(
            @Valid @RequestBody PaiementRequest request,
            @AuthenticationPrincipal Utilisateur utilisateur) {
        PaiementResponse response = paiementService.payer(utilisateur, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter le détail d'un paiement appartenant au passager authentifié")
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<PaiementResponse> consulterPaiement(
            @PathVariable Long id,
            @AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(paiementService.consulterPaiement(id, utilisateur));
    }

    @GetMapping("/mes-paiements")
    @Operation(summary = "Lister les paiements du passager authentifié")
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<Page<PaiementResponse>> listerMesPaiements(
            @AuthenticationPrincipal Utilisateur utilisateur,
            @Parameter(description = "Numéro de la page (commence à 0)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Nombre de paiements par page") @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("id").descending());
        Page<PaiementResponse> paiements = paiementService.listerMesPaiements(utilisateur, pageable);

        return ResponseEntity.ok(paiements);
    }

    @PostMapping("/{id}/remboursement")
    @Operation(summary = "Rembourser un paiement PAYE dont la réservation est annulée")
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<PaiementResponse> rembourser(
            @PathVariable Long id,
            @AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(paiementService.rembourser(id, utilisateur));
    }
}