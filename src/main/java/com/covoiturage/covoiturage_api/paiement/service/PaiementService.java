package com.covoiturage.covoiturage_api.paiement.service;

import com.covoiturage.covoiturage_api.dto.response.ReservationInfoDTO;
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
import com.covoiturage.covoiturage_api.paiement.enums.ModePaiement;
import com.covoiturage.covoiturage_api.paiement.enums.StatutPaiement;
import com.covoiturage.covoiturage_api.paiement.mapper.PaiementMapper;
import com.covoiturage.covoiturage_api.paiement.repository.PaiementRepository;
import com.covoiturage.covoiturage_api.security.AuthenticatedUserProfiles;
import com.covoiturage.covoiturage_api.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaiementService {

    private final ReservationService reservationService;
    private final PaiementRepository paiementRepository;
    private final PaiementMapper paiementMapper;

    public ReservationInfoDTO consulterReservation(Long reservationId) {
        return reservationService.consulterPourPaiement(reservationId);
    }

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

        String quatreDerniersChiffres = extraireQuatreDerniersChiffres(request.mode(),
                request.quatreDerniersChiffres());

        Paiement paiement = paiementMapper.toEntity(request);
        paiement.setMontant(reservation.montantTotal());
        paiement.setStatut(StatutPaiement.PAYE);
        paiement.setQuatreDerniersChiffres(quatreDerniersChiffres);

        return paiementMapper.toResponse(paiementRepository.save(paiement));
    }

    private String extraireQuatreDerniersChiffres(ModePaiement mode, String valeur) {
        if (mode != ModePaiement.CARTE || valeur == null) {
            return null;
        }
        String chiffres = valeur.replaceAll("[\\s-]", "");
        if (!chiffres.matches("\\d{4,19}")) {
            throw new BadRequestException("Les données de carte sont invalides.");
        }
        return chiffres.substring(chiffres.length() - 4);
    }
}
