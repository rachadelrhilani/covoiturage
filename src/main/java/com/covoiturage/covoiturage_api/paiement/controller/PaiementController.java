package com.covoiturage.covoiturage_api.paiement.controller;

import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementRequest;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementResponse;
import com.covoiturage.covoiturage_api.paiement.service.PaiementService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Paiements", description = "Paiement et remboursement des réservations (réservé aux passagers)")
public class PaiementController {

    private final PaiementService paiementService;

    @PostMapping
    @Operation(
            summary = "Payer une réservation confirmée par carte ou en espèces",
            description = "Le montant payé est le montant total de la réservation : il n'est jamais envoyé par le client."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Paiement effectué"),
            @ApiResponse(responseCode = "400", description = "Données invalides (ex. reservationId manquant)"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Utilisateur non passager ou réservation d'un autre passager"),
            @ApiResponse(responseCode = "404", description = "Réservation introuvable"),
            @ApiResponse(responseCode = "409", description = "Réservation non confirmée ou déjà payée")
    })
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<PaiementResponse> payer(
            @Valid @RequestBody PaiementRequest request,
            @AuthenticationPrincipal Utilisateur utilisateur) {
        PaiementResponse response = paiementService.payer(utilisateur, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Consulter le détail d'un paiement appartenant au passager authentifié",
            description = "Un passager ne peut consulter que ses propres paiements."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Détail du paiement"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Utilisateur non passager ou paiement d'un autre passager"),
            @ApiResponse(responseCode = "404", description = "Paiement introuvable")
    })
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<PaiementResponse> consulterPaiement(
            @Parameter(description = "Identifiant du paiement") @PathVariable Long id,
            @AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(paiementService.consulterPaiement(id, utilisateur));
    }

    @GetMapping("/mes-paiements")
    @Operation(
            summary = "Lister les paiements du passager authentifié",
            description = "Résultat paginé, du paiement le plus récent au plus ancien."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste paginée des paiements"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Utilisateur non passager")
    })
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
    @Operation(
            summary = "Rembourser un paiement PAYE dont la réservation est annulée",
            description = "Le statut du paiement passe à REMBOURSE."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paiement remboursé"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Utilisateur non passager ou paiement d'un autre passager"),
            @ApiResponse(responseCode = "404", description = "Paiement introuvable"),
            @ApiResponse(responseCode = "409", description = "Paiement déjà remboursé ou réservation non annulée")
    })
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<PaiementResponse> rembourser(
            @Parameter(description = "Identifiant du paiement à rembourser") @PathVariable Long id,
            @AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(paiementService.rembourser(id, utilisateur));
    }
}