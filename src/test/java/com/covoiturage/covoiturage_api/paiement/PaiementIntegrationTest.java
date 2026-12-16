package com.covoiturage.covoiturage_api.paiement;

import com.covoiturage.covoiturage_api.entity.Conducteur;
import com.covoiturage.covoiturage_api.entity.Passager;
import com.covoiturage.covoiturage_api.entity.PointArret;
import com.covoiturage.covoiturage_api.entity.Trajet;
import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.entity.Vehicule;
import com.covoiturage.covoiturage_api.enums.RoleUtilisateur;
import com.covoiturage.covoiturage_api.enums.StatutTrajet;
import com.covoiturage.covoiturage_api.paiement.entity.Paiement;
import com.covoiturage.covoiturage_api.paiement.enums.StatutPaiement;
import com.covoiturage.covoiturage_api.paiement.repository.PaiementRepository;
import com.covoiturage.covoiturage_api.repository.TrajetRepository;
import com.covoiturage.covoiturage_api.repository.UtilisateurRepository;
import com.covoiturage.covoiturage_api.repository.VehiculeRepository;
import com.covoiturage.covoiturage_api.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:paiement_integration;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class PaiementIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private VehiculeRepository vehiculeRepository;
    @Autowired private TrajetRepository trajetRepository;
    @Autowired private PaiementRepository paiementRepository;
    @Autowired private JwtService jwtService;

    @Test
    void rembourseUnPaiementApresAnnulationDeLaReservation() throws Exception {
        Utilisateur passager = Utilisateur.builder()
                .email("passager.paiement@example.test").motDePasse("inutilise").role(RoleUtilisateur.PASSAGER).build();
        passager.setPassager(Passager.builder()
                .nom("Test").prenom("Sara").email(passager.getEmail()).telephone("0600000001")
                .utilisateur(passager).build());
        utilisateurRepository.saveAndFlush(passager);

        Utilisateur compteConducteur = Utilisateur.builder()
                .email("conducteur.paiement@example.test").motDePasse("inutilise").role(RoleUtilisateur.CONDUCTEUR).build();
        Conducteur conducteur = Conducteur.builder()
                .nom("Test").prenom("Ali").email(compteConducteur.getEmail()).telephone("0600000002")
                .numeroPermis("PERMIS-TEST").utilisateur(compteConducteur).build();
        compteConducteur.setConducteur(conducteur);
        utilisateurRepository.saveAndFlush(compteConducteur);

        Vehicule vehicule = vehiculeRepository.saveAndFlush(Vehicule.builder()
                .marque("Renault").modele("Clio").immatriculation("TEST-100").couleur("Bleu")
                .capacite(4).conducteur(conducteur).build());


        LocalDateTime depart = LocalDateTime.now().plusDays(3);
        Trajet trajet = Trajet.builder()
                .villeDepart("Rabat").villeArrivee("Casablanca").dateDepart(depart)
                .placesPropose(3).statut(StatutTrajet.PUBLIE).conducteur(conducteur).vehicule(vehicule).build();
        trajet.addPointArret(PointArret.builder()
                .ville("Rabat").ordre(0).heureDePassage(depart).prix(BigDecimal.ZERO).build());
        trajet.addPointArret(PointArret.builder()
                .ville("Casablanca").ordre(1).heureDePassage(depart.plusHours(1)).prix(new BigDecimal("50.00")).build());
        trajetRepository.saveAndFlush(trajet);

        String autorisation = "Bearer " + jwtService.generateAccessToken(passager);

        byte[] reservationJson = mockMvc.perform(post("/api/reservations")
                        .header(HttpHeaders.AUTHORIZATION, autorisation)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trajetId":%d,"villeMontee":"Rabat","villeDescente":"Casablanca","nbrPlaces":1}
                                """.formatted(trajet.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.statut").value("CONFIRMEE"))
                .andExpect(jsonPath("$.montantTotal").value(50.0))
                .andReturn().getResponse().getContentAsByteArray();
        long reservationId = objectMapper.readTree(reservationJson).get("id").asLong();

        byte[] paiementJson = mockMvc.perform(post("/api/paiements")
                        .header(HttpHeaders.AUTHORIZATION, autorisation)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reservationId":%d,"montant":50.00,"mode":"ESPECES"}
                                """.formatted(reservationId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.statut").value("PAYE"))
                .andReturn().getResponse().getContentAsByteArray();
        long paiementId = objectMapper.readTree(paiementJson).get("id").asLong();

        mockMvc.perform(patch("/api/reservations/{id}/annuler", reservationId)
                        .header(HttpHeaders.AUTHORIZATION, autorisation))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ANNULEE"));

        mockMvc.perform(post("/api/paiements/{id}/remboursement", paiementId)
                        .header(HttpHeaders.AUTHORIZATION, autorisation))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("REMBOURSE"));

        Paiement paiement = paiementRepository.findById(paiementId).orElseThrow();
        assertThat(paiement.getReservationId()).isEqualTo(reservationId);
        assertThat(paiement.getStatut()).isEqualTo(StatutPaiement.REMBOURSE);
    }
}
