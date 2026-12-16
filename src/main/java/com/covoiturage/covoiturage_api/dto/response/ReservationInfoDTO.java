package com.covoiturage.covoiturage_api.dto.response;

import com.covoiturage.covoiturage_api.enums.StatutReservation;

import java.math.BigDecimal;


public record ReservationInfoDTO(
        StatutReservation statut,
        BigDecimal montantTotal,
        Long proprietaireId
) {}
