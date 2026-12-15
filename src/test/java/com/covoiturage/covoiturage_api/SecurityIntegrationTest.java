package com.covoiturage.covoiturage_api;

import com.covoiturage.covoiturage_api.config.JwtProperties;
import com.covoiturage.covoiturage_api.entity.Conducteur;
import com.covoiturage.covoiturage_api.entity.Passager;
import com.covoiturage.covoiturage_api.entity.Reservation;
import com.covoiturage.covoiturage_api.entity.Trajet;
import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.entity.Vehicule;
import com.covoiturage.covoiturage_api.enums.RoleUtilisateur;
import com.covoiturage.covoiturage_api.enums.StatutReservation;
import com.covoiturage.covoiturage_api.enums.StatutTrajet;
import com.covoiturage.covoiturage_api.paiement.entity.Paiement;
import com.covoiturage.covoiturage_api.paiement.enums.ModePaiement;
import com.covoiturage.covoiturage_api.paiement.enums.StatutPaiement;
import com.covoiturage.covoiturage_api.paiement.repository.PaiementRepository;
import com.covoiturage.covoiturage_api.repository.ConducteurRepository;
import com.covoiturage.covoiturage_api.repository.PassagerRepository;
import com.covoiturage.covoiturage_api.repository.RefreshTokenRepository;
import com.covoiturage.covoiturage_api.repository.ReservationRepository;
import com.covoiturage.covoiturage_api.repository.TrajetRepository;
import com.covoiturage.covoiturage_api.repository.UtilisateurRepository;
import com.covoiturage.covoiturage_api.repository.VehiculeRepository;
import com.covoiturage.covoiturage_api.service.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    private static final String PASSWORD = "IntegrationPassword123!";

    @Autowired private MockMvc mockMvc;
    @Autowired private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private ConducteurRepository conducteurRepository;
    @Autowired private PassagerRepository passagerRepository;
    @Autowired private VehiculeRepository vehiculeRepository;
    @Autowired private TrajetRepository trajetRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private PaiementRepository paiementRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private JwtService jwtService;
    @Autowired private JwtProperties jwtProperties;

    private Utilisateur conducteur;
    private Utilisateur autreConducteur;
    private Utilisateur passager;
    private Utilisateur autrePassager;
    private Vehicule vehiculeAutreConducteur;
    private Trajet trajet;
    private Reservation reservationAutrePassager;
    private Paiement paiementPassager;
    private Paiement paiementAutrePassager;

    @BeforeEach
    void preparerDonnees() {
        paiementRepository.deleteAll();
        reservationRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        trajetRepository.deleteAll();
        vehiculeRepository.deleteAll();
        passagerRepository.deleteAll();
        conducteurRepository.deleteAll();
        utilisateurRepository.deleteAll();

        conducteur = creerConducteur("conducteur@example.test", "AA-100");
        autreConducteur = creerConducteur("autre.conducteur@example.test", "BB-200");
        passager = creerPassager("passager@example.test");
        autrePassager = creerPassager("autre.passager@example.test");

        Vehicule vehiculeConducteur = creerVehicule(conducteur.getConducteur(), "CAR-100");
        vehiculeAutreConducteur = creerVehicule(autreConducteur.getConducteur(), "CAR-200");
        trajet = trajetRepository.saveAndFlush(Trajet.builder()
                .villeDepart("Rabat")
                .villeArrivee("Casablanca")
                .dateDepart(LocalDateTime.now().plusDays(3))
                .placesPropose(3)
                .statut(StatutTrajet.PUBLIE)
                .conducteur(conducteur.getConducteur())
                .vehicule(vehiculeConducteur)
                .build());
        reservationAutrePassager = reservationRepository.saveAndFlush(Reservation.builder()
                .nbrPlaces(1)
                .montantTotal(new BigDecimal("50.00"))
                .dateReservation(LocalDate.now())
                .villeMontee("Rabat")
                .villeDescente("Casablanca")
                .statut(StatutReservation.CONFIRMEE)
                .passager(autrePassager.getPassager())
                .trajet(trajet)
                .build());

        Reservation reservationPassager = reservationRepository.saveAndFlush(Reservation.builder()
                .nbrPlaces(1)
                .montantTotal(new BigDecimal("50.00"))
                .dateReservation(LocalDate.now())
                .villeMontee("Rabat")
                .villeDescente("Casablanca")
                .statut(StatutReservation.CONFIRMEE)
                .passager(passager.getPassager())
                .trajet(trajet)
                .build());
        paiementPassager = creerPaiement(reservationPassager);
        paiementAutrePassager = creerPaiement(reservationAutrePassager);
    }

    @Test
    void loginValideRetourneAccessEtRefreshTokens() throws Exception {
        Tokens tokens = login(conducteur);

        assertNotNull(tokens.accessToken());
        assertNotNull(tokens.refreshToken());
        mockMvc.perform(get("/api/passagers").header("Authorization", bearer(tokens.accessToken())))
                .andExpect(status().isOk());
    }

    @Test
    void loginAvecMotDePasseIncorrectRetourne401() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"conducteur@example.test","motDePasse":"incorrect"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void endpointProtegeSansTokenRetourne401AvecErreurJsonNormalisee() throws Exception {
        mockMvc.perform(get("/api/passagers"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.type").exists())
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.chemin").value("/api/passagers"));
        mockMvc.perform(get("/api/trajets/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/vehicules/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/trajets").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void endpointProtegeRefuseUnAccessTokenExpire() throws Exception {
        String expired = Jwts.builder()
                .subject(conducteur.getEmail())
                .claim("role", RoleUtilisateur.CONDUCTEUR.name())
                .issuedAt(Date.from(Instant.now().minusSeconds(120)))
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.secret())))
                .compact();

        mockMvc.perform(get("/api/passagers").header("Authorization", bearer(expired)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshFaitUneRotationEtInvalideAncienRefreshToken() throws Exception {
        Tokens initial = login(passager);
        Tokens rotated = refresh(initial.refreshToken());

        assertNotEquals(initial.refreshToken(), rotated.refreshToken());
        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(initial.refreshToken())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevoqueLeRefreshToken() throws Exception {
        Tokens tokens = login(passager);

        mockMvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(tokens.refreshToken())))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(tokens.refreshToken())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void compteDesactiveNePeutPasUtiliserSonAccessToken() throws Exception {
        conducteur.setEnabled(false);
        utilisateurRepository.saveAndFlush(conducteur);

        mockMvc.perform(get("/api/passagers").header("Authorization", bearer(jwtService.generateAccessToken(conducteur))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshDUnCompteDesactiveEstRefuseEtRevoque() throws Exception {
        Tokens tokens = login(passager);
        passager.setEnabled(false);
        utilisateurRepository.saveAndFlush(passager);

        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(tokens.refreshToken())))
                .andExpect(status().isUnauthorized());

        passager.setEnabled(true);
        utilisateurRepository.saveAndFlush(passager);
        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(tokens.refreshToken())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passagerNePeutPasPublierUnTrajet() throws Exception {
        LocalDateTime depart = LocalDateTime.now().plusDays(4).withNano(0);
        String request = """
                {"vehiculeId":%d,"placesPropose":2,"pointsArret":[
                  {"ville":"Rabat","ordre":0,"heureDePassage":"%s","prix":0},
                  {"ville":"Casablanca","ordre":1,"heureDePassage":"%s","prix":50}
                ]}
                """.formatted(vehiculeAutreConducteur.getId(), depart, depart.plusHours(2));

        mockMvc.perform(post("/api/trajets").header("Authorization", bearer(login(passager).accessToken()))
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.chemin").value("/api/trajets"));
    }

    @Test
    void conducteurNePeutPasReserverUnePlace() throws Exception {
        mockMvc.perform(post("/api/reservations").header("Authorization", bearer(login(conducteur).accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trajetId":%d,"villeMontee":"Rabat","villeDescente":"Casablanca","nbrPlaces":1}
                                """.formatted(trajet.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void passagerNePeutPasConsulterLaReservationDUnAutrePassager() throws Exception {
        mockMvc.perform(get("/api/reservations/{id}", reservationAutrePassager.getId())
                        .header("Authorization", bearer(login(passager).accessToken())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.chemin").value("/api/reservations/" + reservationAutrePassager.getId()));
        mockMvc.perform(get("/api/reservations/{id}", reservationAutrePassager.getId())
                        .header("Authorization", bearer(login(autrePassager).accessToken())))
                .andExpect(status().isOk());
    }

    @Test
    void passagerConsulteLeDetailDeSonPaiement() throws Exception {
        mockMvc.perform(get("/api/paiements/{id}", paiementPassager.getId())
                        .header("Authorization", bearer(login(passager).accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(paiementPassager.getId()))
                .andExpect(jsonPath("$.montant").value(50.00))
                .andExpect(jsonPath("$.mode").value("CARTE"))
                .andExpect(jsonPath("$.statut").value("PAYE"))
                .andExpect(jsonPath("$.reservationId").value(paiementPassager.getReservationId()));
    }

    @Test
    void paiementInexistantRetourne404() throws Exception {
        mockMvc.perform(get("/api/paiements/{id}", 999999L)
                        .header("Authorization", bearer(login(passager).accessToken())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    void passagerNePeutPasConsulterLePaiementDUnAutrePassager() throws Exception {
        mockMvc.perform(get("/api/paiements/{id}", paiementAutrePassager.getId())
                        .header("Authorization", bearer(login(passager).accessToken())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void conducteurNePeutPasModifierLeVehiculeDUnAutreConducteur() throws Exception {
        mockMvc.perform(put("/api/vehicules/{id}", vehiculeAutreConducteur.getId())
                        .header("Authorization", bearer(login(conducteur).accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"marque":"Test","modele":"Modele","immatriculation":"TEST-900","couleur":"Bleu","capacite":4}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void vehiculeEstReserveAuConducteurProprietaire() throws Exception {
        mockMvc.perform(get("/api/vehicules/{id}", vehiculeAutreConducteur.getId())
                        .header("Authorization", bearer(login(passager).accessToken())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/vehicules/{id}", vehiculeAutreConducteur.getId())
                        .header("Authorization", bearer(login(conducteur).accessToken())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/vehicules/{id}", vehiculeAutreConducteur.getId())
                        .header("Authorization", bearer(login(autreConducteur).accessToken())))
                .andExpect(status().isOk());
    }

    private Paiement creerPaiement(Reservation reservation) {
        Paiement paiement = new Paiement();
        paiement.setMontant(reservation.getMontantTotal());
        paiement.setMode(ModePaiement.CARTE);
        paiement.setStatut(StatutPaiement.PAYE);
        paiement.setQuatreDerniersChiffres("0123");
        paiement.setReservationId(reservation.getId());
        return paiementRepository.saveAndFlush(paiement);
    }

    private Utilisateur creerConducteur(String email, String permis) {
        Utilisateur user = Utilisateur.builder()
                .email(email)
                .motDePasse(passwordEncoder.encode(PASSWORD))
                .role(RoleUtilisateur.CONDUCTEUR)
                .build();
        Conducteur profile = Conducteur.builder()
                .nom("Test")
                .prenom("Conducteur")
                .email(email)
                .telephone("0600000000")
                .numeroPermis(permis)
                .utilisateur(user)
                .build();
        user.setConducteur(profile);
        return utilisateurRepository.saveAndFlush(user);
    }

    private Utilisateur creerPassager(String email) {
        Utilisateur user = Utilisateur.builder()
                .email(email)
                .motDePasse(passwordEncoder.encode(PASSWORD))
                .role(RoleUtilisateur.PASSAGER)
                .build();
        Passager profile = Passager.builder()
                .nom("Test")
                .prenom("Passager")
                .email(email)
                .telephone("0611111111")
                .utilisateur(user)
                .build();
        user.setPassager(profile);
        return utilisateurRepository.saveAndFlush(user);
    }

    private Vehicule creerVehicule(Conducteur proprietaire, String immatriculation) {
        return vehiculeRepository.saveAndFlush(Vehicule.builder()
                .marque("Test")
                .modele("Modele")
                .immatriculation(immatriculation)
                .capacite(4)
                .couleur("Bleu")
                .conducteur(proprietaire)
                .build());
    }

    private Tokens login(Utilisateur user) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","motDePasse":"%s"}
                                """.formatted(user.getEmail(), PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();
        String response = result.getResponse().getContentAsString();
        return new Tokens(jsonString(response, "accessToken"), jsonString(response, "refreshToken"));
    }

    private Tokens refresh(String refreshToken) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(refreshToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();
        String response = result.getResponse().getContentAsString();
        return new Tokens(jsonString(response, "accessToken"), jsonString(response, "refreshToken"));
    }

    private static String jsonString(String json, String key) {
        int colon = json.indexOf(':', json.indexOf('"' + key + '"'));
        int valueStart = json.indexOf('"', colon + 1) + 1;
        int valueEnd = json.indexOf('"', valueStart);
        return json.substring(valueStart, valueEnd);
    }

    private static String refreshBody(String refreshToken) {
        return "{\"refreshToken\":\"" + refreshToken + "\"}";
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private record Tokens(String accessToken, String refreshToken) { }
}