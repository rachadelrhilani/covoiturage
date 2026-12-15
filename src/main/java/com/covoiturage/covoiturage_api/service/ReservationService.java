package com.covoiturage.covoiturage_api.service;

import com.covoiturage.covoiturage_api.dto.request.ReservationRequest;
import com.covoiturage.covoiturage_api.dto.response.ReservationInfoDTO;
import com.covoiturage.covoiturage_api.dto.response.ReservationResponse;
import com.covoiturage.covoiturage_api.entity.Utilisateur;

import java.util.List;

public interface ReservationService {

    ReservationResponse reserverPlaces(Utilisateur utilisateur, ReservationRequest request);

    ReservationResponse consulterReservation(Long reservationId, Utilisateur utilisateur);

    /** Consultation  pour l module dyql l Paiement */
    ReservationInfoDTO consulterPourPaiement(Long reservationId);

    List<ReservationResponse> mesReservations(Utilisateur utilisateur);

    ReservationResponse annulerReservation(Long reservationId, Utilisateur utilisateur);
}
