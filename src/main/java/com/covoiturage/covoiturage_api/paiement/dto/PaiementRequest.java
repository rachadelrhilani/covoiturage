package com.covoiturage.covoiturage_api.paiement.dto;

import com.covoiturage.covoiturage_api.paiement.enums.ModePaiement;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record PaiementRequest(
        @Schema(description = "Identifiant de la réservation", example = "42")
        @NotNull(message = "L'identifiant de la réservation est obligatoire")
        @Positive(message = "L'identifiant de la réservation doit être positif")
        Long reservationId,

        @Schema(description = "Montant indiqué dans la demande ; le montant de référence est celui de la réservation", example = "19.90")
        @NotNull(message = "Le montant est obligatoire")
        @Positive(message = "Le montant doit être strictement positif")
        @Digits(integer = 8, fraction = 2, message = "Le montant doit avoir au plus 8 chiffres avant la virgule et 2 après")
        BigDecimal montant,

        @Schema(description = "Mode de paiement", example = "CARTE")
        @NotNull(message = "Le mode de paiement est obligatoire")
        ModePaiement mode,

        @Schema(description = "Suffixe facultatif de la carte : uniquement les quatre derniers chiffres", example = "0123")
        @Pattern(regexp = "[0-9]{4}", message = "Le suffixe de carte doit contenir exactement quatre chiffres")
        String quatreDerniersChiffres
) {}
