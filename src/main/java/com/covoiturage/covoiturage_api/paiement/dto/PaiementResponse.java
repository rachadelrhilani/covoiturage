package com.covoiturage.covoiturage_api.paiement.dto;

import com.covoiturage.covoiturage_api.paiement.enums.ModePaiement;
import com.covoiturage.covoiturage_api.paiement.enums.StatutPaiement;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

public record PaiementResponse(
        @Schema(description = "Identifiant du paiement", example = "7")
        Long id,

        @Schema(description = "Identifiant de la réservation", example = "42")
        Long reservationId,

        @Schema(description = "Montant du paiement", example = "19.90")
        BigDecimal montant,

        @Schema(description = "Mode de paiement", example = "CARTE")
        ModePaiement mode,

        @Schema(description = "Statut du paiement", example = "REMBOURSE")
        StatutPaiement statut
) {}
