package com.covoiturage.covoiturage_api.controller;

import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementResponse;
import com.covoiturage.covoiturage_api.paiement.service.PaiementServiceImpl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/paiements")
@RequiredArgsConstructor
@Tag(name = "Paiements", description = "Consultation des paiements des passagers")
public class PaiementController {

    private final PaiementServiceImpl paiementServiceImpl;

    @GetMapping("/{id}")
    @Operation(summary = "Consulter le détail d'un paiement appartenant au passager authentifié")
    @PreAuthorize("hasRole('PASSAGER')")
    public ResponseEntity<PaiementResponse> consulterPaiement(
            @PathVariable Long id,
            @AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(paiementServiceImpl.consulterPaiement(id, utilisateur));
    }
}
