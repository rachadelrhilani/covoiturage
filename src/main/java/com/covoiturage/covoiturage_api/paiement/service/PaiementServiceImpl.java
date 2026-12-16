package com.covoiturage.covoiturage_api.paiement.service;

import com.covoiturage.covoiturage_api.dto.response.ReservationInfoDTO;
import com.covoiturage.covoiturage_api.dto.response.ReservationResponse;
import com.covoiturage.covoiturage_api.entity.Passager;
import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.enums.StatutReservation;
import com.covoiturage.covoiturage_api.exception.AccessDeniedActionException;
import com.covoiturage.covoiturage_api.exception.BadRequestException;
import com.covoiturage.covoiturage_api.exception.BusinessRuleException;
import com.covoiturage.covoiturage_api.exception.ResourceNotFoundException;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementRequest;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementResponse;
import com.covoiturage.covoiturage_api.paiement.entity.Paiement;
import com.covoiturage.covoiturage_api.paiement.enums.StatutPaiement;
import com.covoiturage.covoiturage_api.paiement.mapper.PaiementMapper;
import com.covoiturage.covoiturage_api.paiement.repository.PaiementRepository;
import com.covoiturage.covoiturage_api.security.AuthenticatedUserProfiles;
import com.covoiturage.covoiturage_api.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PaiementServiceImpl implements PaiementService{

    private final ReservationService reservationService;
    private final PaiementRepository paiementRepository;
    private final PaiementMapper paiementMapper;

    @Override
    @Transactional(readOnly = true)
    public PaiementResponse consulterPaiement(Long paiementId, Utilisateur utilisateur) {
        Passager passager = AuthenticatedUserProfiles.requirePassager(utilisateur);

        Paiement paiement = paiementRepository.findById(paiementId)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement introuvable : " + paiementId));

        ReservationInfoDTO reservation = reservationService.consulterPourPaiement(paiement.getReservationId());

        if (!reservation.proprietaireId().equals(passager.getId())) {
            throw new AccessDeniedActionException("Vous ne pouvez consulter que vos propres paiements.");
        }

        return paiementMapper.toResponse(paiement);
    }

    @Override
    @Transactional
    public PaiementResponse payer(Utilisateur utilisateur, PaiementRequest request) {
        Passager passager = AuthenticatedUserProfiles.requirePassager(utilisateur);

        if (request == null || request.reservationId() == null || request.mode() == null) {
            throw new BadRequestException("Les données du paiement sont invalides.");
        }

        ReservationInfoDTO reservation = reservationService.consulterPourPaiement(request.reservationId());

        if (!reservation.proprietaireId().equals(passager.getId())) {
            throw new AccessDeniedActionException("Vous ne pouvez payer que vos propres réservations.");
        }

        if (reservation.statut() != StatutReservation.CONFIRMEE) {
            throw new BusinessRuleException("Seule une réservation confirmée peut être payée.");
        }

        if (paiementRepository.existsByReservationId(request.reservationId())) {
            throw new BusinessRuleException("Cette réservation a déjà été payée.");
        }

        Paiement paiement = paiementMapper.toEntity(request);
        paiement.setMontant(reservation.montantTotal());
        paiement.setStatut(StatutPaiement.PAYE);

        return paiementMapper.toResponse(paiementRepository.save(paiement));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PaiementResponse> listerMesPaiements(Utilisateur utilisateur, Pageable pageable) {
        AuthenticatedUserProfiles.requirePassager(utilisateur);

        List<ReservationResponse> reservations = reservationService.mesReservations(utilisateur);

        List<Long> reservationIds = new ArrayList<>();
        for (ReservationResponse reservation : reservations) {
            reservationIds.add(reservation.id());
        }

        if (reservationIds.isEmpty()) {
            return Page.empty(pageable);
        }

        Page<Paiement> paiements = paiementRepository.findByReservationIdIn(reservationIds, pageable);

        return paiements.map(paiementMapper::toResponse);
    }

    @Override
    @Transactional
    public PaiementResponse rembourser(Long paiementId, Utilisateur utilisateur) {
        Passager passager = AuthenticatedUserProfiles.requirePassager(utilisateur);

        Paiement paiement = paiementRepository.findById(paiementId)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement introuvable : " + paiementId));

        ReservationInfoDTO reservation = reservationService.consulterPourPaiement(paiement.getReservationId());

        if (!reservation.proprietaireId().equals(passager.getId())) {
            throw new AccessDeniedActionException("Vous ne pouvez rembourser que vos propres paiements.");
        }

        if (paiement.getStatut() != StatutPaiement.PAYE) {
            throw new BusinessRuleException("Seul un paiement au statut PAYE peut être remboursé.");
        }

        if (reservation.statut() != StatutReservation.ANNULEE) {
            throw new BusinessRuleException("Le remboursement n'est possible que si la réservation est annulée.");
        }

        paiement.setStatut(StatutPaiement.REMBOURSE);

        return paiementMapper.toResponse(paiementRepository.save(paiement));
    }

}
