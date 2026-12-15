package com.covoiturage.covoiturage_api.paiement.service;

import com.covoiturage.covoiturage_api.dto.response.ReservationInfoDTO;
import com.covoiturage.covoiturage_api.entity.Passager;
import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.enums.RoleUtilisateur;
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
import com.covoiturage.covoiturage_api.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaiementServiceImplTest {

    @Mock
    private ReservationService reservationService;

    @Mock
    private PaiementRepository paiementRepository;

    private PaiementServiceImpl paiementServiceImpl;
    private Utilisateur proprietaire;
    private Utilisateur autrePassager;

    @BeforeEach
    void setUp() {
        paiementServiceImpl = new PaiementServiceImpl(reservationService, paiementRepository,
                Mappers.getMapper(PaiementMapper.class));
        proprietaire = utilisateurPassager(1L, "salma@test.com");
        autrePassager = utilisateurPassager(2L, "autre@test.com");
    }

    @Test
    void accepteLePaiementDuProprietaireSurReservationConfirmeeNonPayee() {
        PaiementRequest request = new PaiementRequest(42L, new BigDecimal("999.00"), ModePaiement.CARTE, "0123");
        when(reservationService.consulterPourPaiement(42L))
                .thenReturn(new ReservationInfoDTO(StatutReservation.CONFIRMEE, new BigDecimal("19.90"), 1L));
        when(paiementRepository.existsByReservationId(42L)).thenReturn(false);
        when(paiementRepository.save(any(Paiement.class))).thenAnswer(invocation -> {
            Paiement paiement = invocation.getArgument(0);
            paiement.setId(7L);
            return paiement;
        });

        PaiementResponse response = paiementServiceImpl.payer(proprietaire, request);

        assertThat(response).isEqualTo(new PaiementResponse(7L, 42L, new BigDecimal("19.90"),
                ModePaiement.CARTE, StatutPaiement.PAYE));
        verify(paiementRepository).save(argThat(paiement ->
                paiement.getMontant().compareTo(new BigDecimal("19.90")) == 0
                        && paiement.getMode() == ModePaiement.CARTE
                        && paiement.getStatut() == StatutPaiement.PAYE
                        && "0123".equals(paiement.getQuatreDerniersChiffres())
                        && paiement.getReservationId().equals(42L)));
    }

    @Test
    void neConserveQueLeDernierGroupeDeQuatreChiffresPourUneCarte() {
        PaiementRequest request = new PaiementRequest(42L, new BigDecimal("19.90"), ModePaiement.CARTE,
                "4111 1111 1111 0123");
        when(reservationService.consulterPourPaiement(42L))
                .thenReturn(new ReservationInfoDTO(StatutReservation.CONFIRMEE, new BigDecimal("19.90"), 1L));
        when(paiementRepository.existsByReservationId(42L)).thenReturn(false);
        when(paiementRepository.save(any(Paiement.class))).thenAnswer(invocation -> {
            Paiement paiement = invocation.getArgument(0);
            paiement.setId(7L);
            return paiement;
        });

        PaiementResponse response = paiementServiceImpl.payer(proprietaire, request);

        verify(paiementRepository).save(argThat(paiement ->
                "0123".equals(paiement.getQuatreDerniersChiffres())));
        assertThat(response.toString())
                .doesNotContain("4111 1111 1111 0123")
                .doesNotContain("4111111111110123")
                .doesNotContain("0123");
    }

    @Test
    void neConserveAucuneDonneeBancairePourUnPaiementEnEspeces() {
        PaiementRequest request = new PaiementRequest(42L, new BigDecimal("19.90"), ModePaiement.ESPECES, "0123");
        when(reservationService.consulterPourPaiement(42L))
                .thenReturn(new ReservationInfoDTO(StatutReservation.CONFIRMEE, new BigDecimal("19.90"), 1L));
        when(paiementRepository.existsByReservationId(42L)).thenReturn(false);
        when(paiementRepository.save(any(Paiement.class))).thenAnswer(invocation -> {
            Paiement paiement = invocation.getArgument(0);
            paiement.setId(7L);
            return paiement;
        });

        PaiementResponse response = paiementServiceImpl.payer(proprietaire, request);

        verify(paiementRepository).save(argThat(paiement ->
                paiement.getMode() == ModePaiement.ESPECES
                        && paiement.getQuatreDerniersChiffres() == null));
        assertThat(response).isEqualTo(new PaiementResponse(7L, 42L, new BigDecimal("19.90"),
                ModePaiement.ESPECES, StatutPaiement.PAYE));
    }

    @Test
    void refuseDesDonneesDeCarteInvalidesSansLesExposerDansLeMessage() {
        String donneesSensibles = "4111-1111-1111-12A4";
        PaiementRequest request = new PaiementRequest(42L, new BigDecimal("19.90"), ModePaiement.CARTE,
                donneesSensibles);
        when(reservationService.consulterPourPaiement(42L))
                .thenReturn(new ReservationInfoDTO(StatutReservation.CONFIRMEE, new BigDecimal("19.90"), 1L));
        when(paiementRepository.existsByReservationId(42L)).thenReturn(false);

        assertThatThrownBy(() -> paiementServiceImpl.payer(proprietaire, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Les données de carte sont invalides.")
                .hasMessageNotContaining(donneesSensibles)
                .hasMessageNotContaining("4111");

        verify(paiementRepository, never()).save(any(Paiement.class));
    }

    @Test
    void refuseUnUtilisateurNonProprietaire() {
        PaiementRequest request = new PaiementRequest(42L, new BigDecimal("19.90"), ModePaiement.CARTE, "0123");
        when(reservationService.consulterPourPaiement(42L))
                .thenReturn(new ReservationInfoDTO(StatutReservation.CONFIRMEE, new BigDecimal("19.90"), 1L));

        assertThatThrownBy(() -> paiementServiceImpl.payer(autrePassager, request))
                .isInstanceOf(AccessDeniedActionException.class)
                .hasMessageContaining("propres réservations");

        verifyNoInteractions(paiementRepository);
    }

    @Test
    void refuseUneReservationInexistante() {
        PaiementRequest request = new PaiementRequest(42L, new BigDecimal("19.90"), ModePaiement.CARTE, "0123");
        when(reservationService.consulterPourPaiement(42L))
                .thenThrow(new ResourceNotFoundException("Réservation introuvable : 42"));

        assertThatThrownBy(() -> paiementServiceImpl.payer(proprietaire, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("42");

        verifyNoInteractions(paiementRepository);
    }

    @Test
    void refuseUneReservationNonConfirmee() {
        PaiementRequest request = new PaiementRequest(42L, new BigDecimal("19.90"), ModePaiement.ESPECES, null);
        when(reservationService.consulterPourPaiement(42L))
                .thenReturn(new ReservationInfoDTO(StatutReservation.ANNULEE, new BigDecimal("19.90"), 1L));

        assertThatThrownBy(() -> paiementServiceImpl.payer(proprietaire, request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("confirmée");

        verifyNoInteractions(paiementRepository);
    }

    @Test
    void refuseUneReservationDejaPayee() {
        PaiementRequest request = new PaiementRequest(42L, new BigDecimal("19.90"), ModePaiement.CARTE, "0123");
        when(reservationService.consulterPourPaiement(42L))
                .thenReturn(new ReservationInfoDTO(StatutReservation.CONFIRMEE, new BigDecimal("19.90"), 1L));
        when(paiementRepository.existsByReservationId(42L)).thenReturn(true);

        assertThatThrownBy(() -> paiementServiceImpl.payer(proprietaire, request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("déjà été payée");

        verify(paiementRepository, never()).save(any(Paiement.class));
    }

    @Test
    void refuseDesDonneesInvalides() {
        PaiementRequest request = new PaiementRequest(42L, new BigDecimal("19.90"), null, null);

        assertThatThrownBy(() -> paiementServiceImpl.payer(proprietaire, request))
                .isInstanceOf(BadRequestException.class);

        verifyNoInteractions(reservationService, paiementRepository);
    }

    private Utilisateur utilisateurPassager(Long id, String email) {
        Passager passager = Passager.builder()
                .id(id)
                .nom("Fassi")
                .prenom("Salma")
                .email(email)
                .build();
        Utilisateur utilisateur = Utilisateur.builder()
                .id(id)
                .role(RoleUtilisateur.PASSAGER)
                .passager(passager)
                .build();
        passager.setUtilisateur(utilisateur);
        return utilisateur;
    }
}
