package com.covoiturage.covoiturage_api.dto.response;

import com.covoiturage.covoiturage_api.enums.StatutReservation;

import java.math.BigDecimal;

/** Informations internes de réservation. Le propriétaire est identifié par son profil passager. */
public record ReservationInfoDTO(
        StatutReservation statut,
        BigDecimal montantTotal,
        Long proprietaireId
) {}
