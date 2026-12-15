package com.covoiturage.covoiturage_api.paiement.repository;

import com.covoiturage.covoiturage_api.paiement.enums.ModePaiement;
import com.covoiturage.covoiturage_api.paiement.entity.Paiement;
import com.covoiturage.covoiturage_api.paiement.enums.StatutPaiement;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;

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
        Long id = repository.saveAndFlush(paiementAvecSuffixe("0123")).getId();
        entityManager.clear();

        assertThat(id).isNotNull();
        Paiement paiement = repository.findById(id).orElseThrow();
        assertThat(paiement.getMontant()).isEqualByComparingTo("19.90");
        assertThat(paiement.getMode()).isEqualTo(ModePaiement.CARTE);
        assertThat(paiement.getStatut()).isEqualTo(StatutPaiement.PAYE);
        assertThat(paiement.getQuatreDerniersChiffres()).isEqualTo("0123");
        assertThat(paiement.getReservationId()).isEqualTo(42L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"123", "12345", "12A4", "4111111111110123"})
    void refuseUnSuffixeQuiNeContientPasExactementQuatreChiffres(String suffixe) {
        assertThatThrownBy(() -> repository.saveAndFlush(paiementAvecSuffixe(suffixe)))
                .isInstanceOf(ConstraintViolationException.class);
    }

    private Paiement paiementAvecSuffixe(String suffixe) {
        Paiement paiement = new Paiement();
        paiement.setMontant(new BigDecimal("19.90"));
        paiement.setMode(ModePaiement.CARTE);
        paiement.setStatut(StatutPaiement.PAYE);
        paiement.setQuatreDerniersChiffres(suffixe);
        paiement.setReservationId(42L);
        return paiement;
    }
}
