package com.covoiturage.covoiturage_api.paiement.service;

import com.covoiturage.covoiturage_api.dto.response.ReservationInfoDTO;
import com.covoiturage.covoiturage_api.dto.response.ReservationResponse;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaiementServiceImplTest {

    private static final BigDecimal MONTANT_RESERVATION = new BigDecimal("19.90");
    private static final PaiementRequest DEMANDE =
            new PaiementRequest(42L, new BigDecimal("999.00"), ModePaiement.CARTE, "0123");

    @Mock
    private ReservationService reservationService;

    @Mock
    private PaiementRepository paiementRepository;

    private PaiementServiceImpl paiementService;
    private final Utilisateur proprietaire = utilisateurPassager(1L);

    @BeforeEach
    void setUp() {
        paiementService = new PaiementServiceImpl(reservationService, paiementRepository,
                Mappers.getMapper(PaiementMapper.class));
    }

    @Test
    void accepteLePaiementDuProprietaireSurReservationConfirmeeNonPayee() {
        simulerReservation(StatutReservation.CONFIRMEE, 1L);
        when(paiementRepository.existsByReservationId(42L)).thenReturn(false);
        when(paiementRepository.save(any(Paiement.class))).thenAnswer(invocation -> {
            Paiement paiement = invocation.getArgument(0);
            paiement.setId(7L);
            return paiement;
        });

        PaiementResponse response = paiementService.payer(proprietaire, DEMANDE);

        assertThat(response).isEqualTo(new PaiementResponse(7L, 42L, MONTANT_RESERVATION,
                ModePaiement.CARTE, StatutPaiement.PAYE));
        ArgumentCaptor<Paiement> paiementEnregistre = ArgumentCaptor.forClass(Paiement.class);
        verify(paiementRepository).save(paiementEnregistre.capture());
        assertThat(paiementEnregistre.getValue().getQuatreDerniersChiffres()).isEqualTo("0123");
    }

    @Test
    void consulteLePaiementDuProprietaire() {
        simulerPaiementExistant();
        simulerReservation(StatutReservation.CONFIRMEE, 1L);

        PaiementResponse response = paiementService.consulterPaiement(7L, proprietaire);

        assertThat(response).isEqualTo(new PaiementResponse(7L, 42L, MONTANT_RESERVATION,
                ModePaiement.CARTE, StatutPaiement.PAYE));
    }

    @Test
    void refuseLaConsultationDuPaiementDUnAutrePassager() {
        simulerPaiementExistant();
        simulerReservation(StatutReservation.CONFIRMEE, 2L);

        assertThatThrownBy(() -> paiementService.consulterPaiement(7L, proprietaire))
                .isInstanceOf(AccessDeniedActionException.class);
    }

    @Test
    void refuseLaConsultationDUnPaiementIntrouvable() {
        when(paiementRepository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paiementService.consulterPaiement(7L, proprietaire))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(reservationService);
    }

    @Test
    void rembourseUnPaiementPourUneReservationAnnulee() {
        Paiement paiement = simulerPaiementExistant();
        simulerReservation(StatutReservation.ANNULEE, 1L);
        when(paiementRepository.save(paiement)).thenReturn(paiement);

        PaiementResponse response = paiementService.rembourser(7L, proprietaire);

        assertThat(response.statut()).isEqualTo(StatutPaiement.REMBOURSE);
        verify(paiementRepository).save(paiement);
    }

    @Test
    void refuseUnRemboursementSiLaReservationNestPasAnnulee() {
        simulerPaiementExistant();
        simulerReservation(StatutReservation.CONFIRMEE, 1L);

        assertThatThrownBy(() -> paiementService.rembourser(7L, proprietaire))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("annulée");
        verify(paiementRepository, never()).save(any(Paiement.class));
    }

    @Test
    void refuseUnRemboursementPourUnPaiementIntrouvable() {
        when(paiementRepository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paiementService.rembourser(7L, proprietaire))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("7");

        verifyNoInteractions(reservationService);
        verify(paiementRepository, never()).save(any(Paiement.class));
    }

    @Test
    void refuseUnRemboursementDuPaiementDUnAutrePassager() {
        simulerPaiementExistant();
        simulerReservation(StatutReservation.ANNULEE, 2L);

        assertThatThrownBy(() -> paiementService.rembourser(7L, proprietaire))
                .isInstanceOf(AccessDeniedActionException.class)
                .hasMessageContaining("propres paiements");

        verify(paiementRepository, never()).save(any(Paiement.class));
    }

    @Test
    void refuseUnRemboursementDUnPaiementDejaRembourse() {
        Paiement paiement = simulerPaiementExistant();
        paiement.setStatut(StatutPaiement.REMBOURSE);
        simulerReservation(StatutReservation.ANNULEE, 1L);

        assertThatThrownBy(() -> paiementService.rembourser(7L, proprietaire))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("PAYE");

        verify(paiementRepository, never()).save(any(Paiement.class));
    }

    @Test
    void refuseUnUtilisateurNonProprietaire() {
        simulerReservation(StatutReservation.CONFIRMEE, 2L);

        assertThatThrownBy(() -> paiementService.payer(proprietaire, DEMANDE))
                .isInstanceOf(AccessDeniedActionException.class)
                .hasMessageContaining("propres réservations");

        verifyNoInteractions(paiementRepository);
    }

    @Test
    void refuseUneReservationInexistante() {
        when(reservationService.consulterPourPaiement(42L))
                .thenThrow(new ResourceNotFoundException("Réservation introuvable : 42"));

        assertThatThrownBy(() -> paiementService.payer(proprietaire, DEMANDE))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("42");

        verifyNoInteractions(paiementRepository);
    }

    @Test
    void refuseUneReservationNonConfirmee() {
        simulerReservation(StatutReservation.ANNULEE, 1L);

        assertThatThrownBy(() -> paiementService.payer(proprietaire, DEMANDE))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("confirmée");

        verifyNoInteractions(paiementRepository);
    }

    @Test
    void refuseUneReservationDejaPayee() {
        simulerReservation(StatutReservation.CONFIRMEE, 1L);
        when(paiementRepository.existsByReservationId(42L)).thenReturn(true);

        assertThatThrownBy(() -> paiementService.payer(proprietaire, DEMANDE))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("déjà été payée");

        verify(paiementRepository, never()).save(any(Paiement.class));
    }

    @Test
    void refuseUneDemandeSansModeDePaiement() {
        PaiementRequest request = new PaiementRequest(42L, MONTANT_RESERVATION, null, null);

        assertThatThrownBy(() -> paiementService.payer(proprietaire, request))
                .isInstanceOf(BadRequestException.class);

        verifyNoInteractions(reservationService, paiementRepository);
    }

    @Test
    void refuseUneDemandeSansIdentifiantDeReservation() {
        PaiementRequest request = new PaiementRequest(null, MONTANT_RESERVATION, ModePaiement.CARTE, null);

        assertThatThrownBy(() -> paiementService.payer(proprietaire, request))
                .isInstanceOf(BadRequestException.class);

        verifyNoInteractions(reservationService, paiementRepository);
    }

    @Test
    void refuseUneDemandeNulle() {
        assertThatThrownBy(() -> paiementService.payer(proprietaire, null))
                .isInstanceOf(BadRequestException.class);

        verifyNoInteractions(reservationService, paiementRepository);
    }

    @Test
    void listeLesPaiementsDuPassagerAvecPagination() {
        Pageable pageable = PageRequest.of(0, 10);
        Paiement paiement = creerPaiement();
        when(reservationService.mesReservations(proprietaire))
                .thenReturn(List.of(creerReservationResponse()));
        when(paiementRepository.findByReservationIdIn(List.of(42L), pageable))
                .thenReturn(new PageImpl<>(List.of(paiement), pageable, 1));

        Page<PaiementResponse> resultat = paiementService.listerMesPaiements(proprietaire, pageable);

        assertThat(resultat.getTotalElements()).isEqualTo(1);
        assertThat(resultat.getContent()).containsExactly(new PaiementResponse(7L, 42L,
                MONTANT_RESERVATION, ModePaiement.CARTE, StatutPaiement.PAYE));
    }

    @Test
    void retourneUnePageVideSiLePassagerNaAucuneReservation() {
        Pageable pageable = PageRequest.of(0, 10);
        when(reservationService.mesReservations(proprietaire)).thenReturn(List.of());

        Page<PaiementResponse> resultat = paiementService.listerMesPaiements(proprietaire, pageable);

        assertThat(resultat.getContent()).isEmpty();
        assertThat(resultat.getTotalElements()).isZero();
        verifyNoInteractions(paiementRepository);
    }

    private void simulerReservation(StatutReservation statut, Long proprietaireId) {
        when(reservationService.consulterPourPaiement(42L))
                .thenReturn(new ReservationInfoDTO(statut, MONTANT_RESERVATION, proprietaireId));
    }

    private Paiement creerPaiement() {
        Paiement paiement = new Paiement();
        paiement.setId(7L);
        paiement.setReservationId(42L);
        paiement.setMontant(MONTANT_RESERVATION);
        paiement.setMode(ModePaiement.CARTE);
        paiement.setStatut(StatutPaiement.PAYE);
        return paiement;
    }

    private Paiement simulerPaiementExistant() {
        Paiement paiement = creerPaiement();
        when(paiementRepository.findById(7L)).thenReturn(Optional.of(paiement));
        return paiement;
    }

    private ReservationResponse creerReservationResponse() {
        return new ReservationResponse(42L, 1L, 1L, "Salma Alaoui", "Settat", "Marrakech",
                1, MONTANT_RESERVATION, LocalDate.of(2026, 12, 18), StatutReservation.CONFIRMEE);
    }

    private Utilisateur utilisateurPassager(Long id) {
        return Utilisateur.builder()
                .role(RoleUtilisateur.PASSAGER)
                .passager(Passager.builder().id(id).build())
                .build();
    }
}