package com.covoiturage.covoiturage_api.paiement;

import com.covoiturage.covoiturage_api.paiement.dto.PaiementRequest;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementResponse;
import com.covoiturage.covoiturage_api.paiement.entity.Paiement;
import com.covoiturage.covoiturage_api.paiement.enums.ModePaiement;
import com.covoiturage.covoiturage_api.paiement.enums.StatutPaiement;
import com.covoiturage.covoiturage_api.paiement.mapper.PaiementMapper;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PaiementDtoTest {

    @Test
    void refuseUnMontantTropPrecisEtUnSuffixeInvalide() {
        PaiementRequest request = new PaiementRequest(42L, new BigDecimal("19.999"), ModePaiement.CARTE, "12A4");

        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(request))
                    .extracting(violation -> violation.getPropertyPath().toString())
                    .containsExactlyInAnyOrder("montant", "quatreDerniersChiffres");
        }
    }

    @Test
    void convertitLaDemandePuisConstruitLaReponseAvecLeStatutAttribueCoteServeur() {
        PaiementMapper mapper = Mappers.getMapper(PaiementMapper.class);
        BigDecimal montant = new BigDecimal("19.90");
        PaiementRequest request = new PaiementRequest(42L, montant, ModePaiement.CARTE, "0123");

        Paiement paiement = mapper.toEntity(request);

        assertThat(paiement.getId()).isNull();
        assertThat(paiement.getStatut()).isNull();
        assertThat(paiement.getQuatreDerniersChiffres()).isEqualTo("0123");

        paiement.setId(7L);
        paiement.setStatut(StatutPaiement.EN_ATTENTE);
        assertThat(mapper.toResponse(paiement))
                .isEqualTo(new PaiementResponse(7L, 42L, montant, ModePaiement.CARTE, StatutPaiement.EN_ATTENTE));
    }
}
