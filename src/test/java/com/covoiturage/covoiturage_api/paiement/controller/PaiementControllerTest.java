package com.covoiturage.covoiturage_api.paiement.controller;

import com.covoiturage.covoiturage_api.config.SecurityConfig;
import com.covoiturage.covoiturage_api.config.SecurityErrorHandlers;
import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.enums.RoleUtilisateur;
import com.covoiturage.covoiturage_api.exception.AccessDeniedActionException;
import com.covoiturage.covoiturage_api.exception.BusinessRuleException;
import com.covoiturage.covoiturage_api.exception.ResourceNotFoundException;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementRequest;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementResponse;
import com.covoiturage.covoiturage_api.paiement.enums.ModePaiement;
import com.covoiturage.covoiturage_api.paiement.enums.StatutPaiement;
import com.covoiturage.covoiturage_api.paiement.service.PaiementService;
import com.covoiturage.covoiturage_api.service.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaiementController.class)
@Import({SecurityConfig.class, SecurityErrorHandlers.class})
class PaiementControllerTest {

    private static final String URL = "/api/paiements";
    private static final String JSON_VALIDE = """
            {"reservationId":42,"montant":19.90,"mode":"CARTE","quatreDerniersChiffres":"0123"}
            """;
    private static final PaiementRequest DEMANDE =
            new PaiementRequest(42L, new BigDecimal("19.90"), ModePaiement.CARTE, "0123");
    private static final PaiementResponse REPONSE =
            new PaiementResponse(7L, 42L, new BigDecimal("19.90"), ModePaiement.CARTE, StatutPaiement.PAYE);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaiementService paiementService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private final Utilisateur passager = Utilisateur.builder()
            .email("passager@example.test").role(RoleUtilisateur.PASSAGER).build();

    @Test
    void creeUnPaiementEtRetourne201() throws Exception {
        when(paiementService.payer(passager, DEMANDE)).thenReturn(REPONSE);

        ResultActions resultat = envoyerPaiement(JSON_VALIDE).andExpect(status().isCreated());

        verifierPaiementJson(resultat);
    }

    @Test
    void retourneLeDetailDuPaiement() throws Exception {
        when(paiementService.consulterPaiement(7L, passager)).thenReturn(REPONSE);

        ResultActions resultat = mockMvc.perform(get(URL + "/7").with(user(passager)))
                .andExpect(status().isOk());

        verifierPaiementJson(resultat);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            """
            {"reservationId":42,"montant":19.999,"mode":"CARTE","quatreDerniersChiffres":"0123"}
            """,
            """
            {"reservationId":42,"montant":19.90,"mode":"CARTE","quatreDerniersChiffres":"12A4"}
            """
    })
    void refuseUnMontantTropPrecisOuUnSuffixeInvalideAvec400(String jsonInvalide) throws Exception {
        envoyerPaiement(jsonInvalide)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(jsonPath("$.instance").value(URL));
        verifyNoInteractions(paiementService);
    }

    @Test
    void refuseLaConsultationDuPaiementDUnAutrePassagerAvec403() throws Exception {
        String message = "Vous ne pouvez consulter que vos propres paiements.";
        when(paiementService.consulterPaiement(7L, passager))
                .thenThrow(new AccessDeniedActionException(message));

        ResultActions resultat = mockMvc.perform(get(URL + "/7").with(user(passager)));

        verifierErreurJson(resultat, 403, "ACCESS_DENIED", URL + "/7")
                .andExpect(jsonPath("$.message").value(message));
    }

    @Test
    void refuseUnConducteurAvec403() throws Exception {
        Utilisateur conducteur = Utilisateur.builder()
                .email("conducteur@example.test").role(RoleUtilisateur.CONDUCTEUR).build();

        ResultActions resultat = mockMvc.perform(get(URL + "/7").with(user(conducteur)));

        verifierErreurJson(resultat, 403, "ACCESS_DENIED", URL + "/7");
        verifyNoInteractions(paiementService);
    }

    @Test
    void retourne404QuandLePaiementEstIntrouvable() throws Exception {
        String message = "Paiement introuvable : 7";
        when(paiementService.consulterPaiement(7L, passager))
                .thenThrow(new ResourceNotFoundException(message));

        ResultActions resultat = mockMvc.perform(get(URL + "/7").with(user(passager)));

        verifierErreurJson(resultat, 404, "RESOURCE_NOT_FOUND", URL + "/7")
                .andExpect(jsonPath("$.message").value(message));
    }

    @Test
    void retourne409QuandLaReservationEstDejaPayee() throws Exception {
        String message = "Cette réservation a déjà été payée.";
        when(paiementService.payer(passager, DEMANDE)).thenThrow(new BusinessRuleException(message));

        verifierErreurJson(envoyerPaiement(JSON_VALIDE), 409, "BUSINESS_RULE_VIOLATION", URL)
                .andExpect(jsonPath("$.message").value(message));
    }

    private ResultActions envoyerPaiement(String json) throws Exception {
        return mockMvc.perform(post(URL).with(user(passager))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private void verifierPaiementJson(ResultActions resultat) throws Exception {
        resultat.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.reservationId").value(42))
                .andExpect(jsonPath("$.montant").value(19.90))
                .andExpect(jsonPath("$.mode").value("CARTE"))
                .andExpect(jsonPath("$.statut").value("PAYE"))
                .andExpect(jsonPath("$.quatreDerniersChiffres").doesNotHaveJsonPath());
    }

    private ResultActions verifierErreurJson(ResultActions resultat, int code, String type, String chemin)
            throws Exception {
        return resultat.andExpect(status().is(code))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.type").value(type))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.chemin").value(chemin));
    }
}
