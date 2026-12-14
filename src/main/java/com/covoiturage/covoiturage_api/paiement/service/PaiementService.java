package com.covoiturage.covoiturage_api.paiement.service;

import com.covoiturage.covoiturage_api.dto.response.ReservationInfoDTO;
import com.covoiturage.covoiturage_api.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PaiementService {

    private final ReservationService reservationService;

    public ReservationInfoDTO consulterReservation(Long reservationId) {
        return reservationService.consulterPourPaiement(reservationId);
    }
}
