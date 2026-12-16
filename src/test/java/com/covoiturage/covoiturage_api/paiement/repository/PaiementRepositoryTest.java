package com.covoiturage.covoiturage_api.paiement.repository;

import com.covoiturage.covoiturage_api.paiement.entity.Paiement;
import com.covoiturage.covoiturage_api.paiement.enums.ModePaiement;
import com.covoiturage.covoiturage_api.paiement.enums.StatutPaiement;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class PaiementRepositoryTest {

    @Autowired
    private PaiementRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void enregistreEtRelitUnPaiementSansReservationExistante() {
        Long id = repository.saveAndFlush(nouveauPaiement(42L)).getId();
        entityManager.clear();

        assertThat(id).isNotNull();
        Paiement paiement = repository.findById(id).orElseThrow();
        assertThat(paiement.getMontant()).isEqualByComparingTo("19.90");
        assertThat(paiement.getMode()).isEqualTo(ModePaiement.CARTE);
        assertThat(paiement.getStatut()).isEqualTo(StatutPaiement.PAYE);
        assertThat(paiement.getQuatreDerniersChiffres()).isEqualTo("0123");
        assertThat(paiement.getReservationId()).isEqualTo(42L);
    }

    @Test
    void refuseDePersisterUnSuffixeDePlusDeQuatreChiffres() {
        Paiement paiement = nouveauPaiement(42L);
        paiement.setQuatreDerniersChiffres("01234");

        assertThatThrownBy(() -> repository.saveAndFlush(paiement))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void detecteUniquementUneReservationDejaPayee() {
        repository.saveAndFlush(nouveauPaiement(42L));

        assertThat(repository.existsByReservationId(42L)).isTrue();
        assertThat(repository.existsByReservationId(99L)).isFalse();
    }

    @Test
    void filtreLesPaiementsParReservationEtAppliqueLaPagination() {
        repository.saveAndFlush(nouveauPaiement(42L));
        repository.saveAndFlush(nouveauPaiement(43L));
        repository.saveAndFlush(nouveauPaiement(99L));

        Page<Paiement> page = repository.findByReservationIdIn(List.of(42L, 43L),
                PageRequest.of(0, 1, Sort.by("reservationId")));

        assertThat(page.getContent()).extracting(Paiement::getReservationId).containsExactly(42L);
        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    private Paiement nouveauPaiement(Long reservationId) {
        Paiement paiement = new Paiement();
        paiement.setMontant(new BigDecimal("19.90"));
        paiement.setMode(ModePaiement.CARTE);
        paiement.setStatut(StatutPaiement.PAYE);
        paiement.setQuatreDerniersChiffres("0123");
        paiement.setReservationId(reservationId);
        return paiement;
    }
}
