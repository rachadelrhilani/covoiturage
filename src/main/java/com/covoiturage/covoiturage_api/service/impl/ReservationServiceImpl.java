package com.covoiturage.covoiturage_api.service.impl;

import com.covoiturage.covoiturage_api.dto.request.ReservationRequest;
import com.covoiturage.covoiturage_api.dto.response.ReservationInfoDTO;
import com.covoiturage.covoiturage_api.dto.response.ReservationResponse;
import com.covoiturage.covoiturage_api.entity.Passager;
import com.covoiturage.covoiturage_api.entity.PointArret;
import com.covoiturage.covoiturage_api.entity.Reservation;
import com.covoiturage.covoiturage_api.entity.Trajet;
import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.enums.StatutReservation;
import com.covoiturage.covoiturage_api.enums.StatutTrajet;
import com.covoiturage.covoiturage_api.exception.AccessDeniedActionException;
import com.covoiturage.covoiturage_api.exception.BadRequestException;
import com.covoiturage.covoiturage_api.exception.BusinessRuleException;
import com.covoiturage.covoiturage_api.exception.ResourceNotFoundException;
import com.covoiturage.covoiturage_api.mapper.ReservationMapper;
import com.covoiturage.covoiturage_api.repository.ReservationRepository;
import com.covoiturage.covoiturage_api.repository.TrajetRepository;
import com.covoiturage.covoiturage_api.security.AuthenticatedUserProfiles;
import com.covoiturage.covoiturage_api.service.ReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class ReservationServiceImpl implements ReservationService {

    private final ReservationRepository reservationRepository;
    private final TrajetRepository trajetRepository;
    private final ReservationMapper reservationMapper;

    @Override
    @Transactional
    public ReservationResponse reserverPlaces(Utilisateur utilisateur, ReservationRequest request) {
        Passager passager = AuthenticatedUserProfiles.requirePassager(utilisateur);

        Trajet trajet = trajetRepository.findDetailById(request.trajetId())
                .orElseThrow(() -> new ResourceNotFoundException("Trajet introuvable : " + request.trajetId()));

        if (trajet.getStatut() != StatutTrajet.PUBLIE) {
            logReservationConflict("trip_not_available", null, trajet.getId(), passager.getId());
            throw new BusinessRuleException("Ce trajet n'est pas disponible à la réservation (statut : " + trajet.getStatut() + ").");
        }

        if (reservationRepository.existsByPassagerIdAndTrajetIdAndStatut(
                passager.getId(), trajet.getId(), StatutReservation.CONFIRMEE)) {
            logReservationConflict("duplicate_active_reservation", null, trajet.getId(), passager.getId());
            throw new BusinessRuleException("Vous avez déjà une réservation confirmée sur ce trajet.");
        }

        int placesRestantes = trajet.calculerPlacesRestantes();
        if (request.nbrPlaces() < 1 || request.nbrPlaces() > placesRestantes) {
            logReservationConflict("trip_full_or_insufficient_seats", null, trajet.getId(), passager.getId());
            throw new BusinessRuleException("Places insuffisantes : " + placesRestantes + " place(s) disponible(s).");
        }

        PointArret montee = trouverPointSurTrajet(trajet, request.villeMontee());
        PointArret descente = trouverPointSurTrajet(trajet, request.villeDescente());

        if (montee.getOrdre() >= descente.getOrdre()) {
            throw new BadRequestException("La ville de montée doit être située avant la ville de descente.");
        }

        BigDecimal prixSegment = descente.getPrix().subtract(montee.getPrix());
        BigDecimal montantTotal = prixSegment
                .multiply(BigDecimal.valueOf(request.nbrPlaces()))
                .setScale(2, RoundingMode.HALF_UP);

        Reservation reservation = Reservation.builder()
                .villeMontee(montee.getVille())
                .villeDescente(descente.getVille())
                .nbrPlaces(request.nbrPlaces())
                .montantTotal(montantTotal)
                .statut(StatutReservation.CONFIRMEE)
                .dateReservation(LocalDate.now())
                .passager(passager)
                .trajet(trajet)
                .build();

        trajet.getReservations().add(reservation);
        mettreAJourStatutTrajet(trajet);

        Reservation saved = reservationRepository.save(reservation);
        logBusinessEvent("reservation_created", saved, passager.getId());

        return reservationMapper.toResponse(saved);
    }

    @Override
    public ReservationResponse consulterReservation(Long reservationId, Utilisateur utilisateur) {
        Passager passager = AuthenticatedUserProfiles.requirePassager(utilisateur);
        Reservation reservation = reservationRepository.findDetailById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable : " + reservationId));

        if (!reservation.getPassager().getId().equals(passager.getId())) {
            throw new AccessDeniedActionException("Vous ne pouvez consulter que vos propres réservations.");
        }

        return reservationMapper.toResponse(reservation);
    }

    @Override
    public ReservationInfoDTO consulterPourPaiement(Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable : " + reservationId));

        return new ReservationInfoDTO(
                reservation.getStatut(),
                reservation.getMontantTotal(),
                reservation.getPassager().getId()
        );
    }

    @Override
    public List<ReservationResponse> mesReservations(Utilisateur utilisateur) {
        Long passagerId = AuthenticatedUserProfiles.requirePassager(utilisateur).getId();
        return reservationRepository.findByPassagerId(passagerId).stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ReservationResponse annulerReservation(Long reservationId, Utilisateur utilisateur) {
        Passager passager = AuthenticatedUserProfiles.requirePassager(utilisateur);
        Reservation reservation = reservationRepository.findDetailById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable : " + reservationId));

        if (!reservation.getPassager().getId().equals(passager.getId())) {
            throw new AccessDeniedActionException("Vous ne pouvez annuler que vos propres réservations.");
        }

        if (reservation.getStatut() == StatutReservation.ANNULEE) {
            logReservationConflict("reservation_already_cancelled", reservation.getId(),
                    reservation.getTrajet().getId(), passager.getId());
            throw new BusinessRuleException("Cette réservation est déjà annulée.");
        }

        Trajet trajet = reservation.getTrajet();

        if (LocalDateTime.now().isAfter(trajet.getDateDepart().minusHours(24))) {
            logReservationConflict("cancellation_deadline_exceeded", reservation.getId(), trajet.getId(), passager.getId());
            throw new BusinessRuleException("Annulation impossible à moins de 24 heures du départ.");
        }

        reservation.setStatut(StatutReservation.ANNULEE);
        mettreAJourStatutTrajet(trajet);

        logBusinessEvent("reservation_cancelled", reservation, passager.getId());

        return reservationMapper.toResponse(reservation);
    }

    private PointArret trouverPointSurTrajet(Trajet trajet, String ville) {
        return trajet.getPointsArret().stream()
                .filter(p -> p.getVille().equalsIgnoreCase(ville.trim()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("La ville '" + ville + "' ne fait pas partie de ce trajet."));
    }

    private void mettreAJourStatutTrajet(Trajet trajet) {
        if (trajet.getStatut() == StatutTrajet.ANNULE || trajet.getStatut() == StatutTrajet.TERMINE) {
            return;
        }
        if (trajet.calculerPlacesRestantes() == 0) {
            trajet.setStatut(StatutTrajet.COMPLET);
        } else {
            trajet.setStatut(StatutTrajet.PUBLIE);
        }
    }

    private void logBusinessEvent(String event, Reservation reservation, Long passagerId) {
        String oldBusinessId = MDC.get("business_id");
        String oldBusinessType = MDC.get("business_type");
        String oldTripId = MDC.get("trip_id");
        MDC.put("business_id", String.valueOf(reservation.getId()));
        MDC.put("business_type", "reservation");
        MDC.put("trip_id", String.valueOf(reservation.getTrajet().getId()));
        try {
            log.info("business_event={} reservation_id={} trip_id={} passenger_id={} places={} total={}",
                    event, reservation.getId(), reservation.getTrajet().getId(), passagerId,
                    reservation.getNbrPlaces(), reservation.getMontantTotal());
        } finally {
            restoreMdc("business_id", oldBusinessId);
            restoreMdc("business_type", oldBusinessType);
            restoreMdc("trip_id", oldTripId);
        }
    }

    private void logReservationConflict(String reason, Long reservationId, Long trajetId, Long passagerId) {
        String oldBusinessId = MDC.get("business_id");
        String oldBusinessType = MDC.get("business_type");
        String oldTripId = MDC.get("trip_id");
        MDC.put("business_id", String.valueOf(reservationId == null ? trajetId : reservationId));
        MDC.put("business_type", reservationId == null ? "trip" : "reservation");
        MDC.put("trip_id", String.valueOf(trajetId));
        try {
            log.warn("business_event=reservation_conflict reason={} reservation_id={} trip_id={} passenger_id={}",
                    reason, reservationId, trajetId, passagerId);
        } finally {
            restoreMdc("business_id", oldBusinessId);
            restoreMdc("business_type", oldBusinessType);
            restoreMdc("trip_id", oldTripId);
        }
    }

    private void restoreMdc(String key, String previousValue) {
        if (previousValue == null) {
            MDC.remove(key);
        } else {
            MDC.put(key, previousValue);
        }
    }
}
