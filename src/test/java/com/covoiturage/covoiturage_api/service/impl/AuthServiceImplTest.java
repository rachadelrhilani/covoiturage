package com.covoiturage.covoiturage_api.service.impl;

import com.covoiturage.covoiturage_api.dto.auth.AuthResponse;
import com.covoiturage.covoiturage_api.dto.auth.RegisterConducteurRequest;
import com.covoiturage.covoiturage_api.dto.auth.RegisterPassagerRequest;
import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.enums.RoleUtilisateur;
import com.covoiturage.covoiturage_api.exception.BusinessRuleException;
import com.covoiturage.covoiturage_api.repository.ConducteurRepository;
import com.covoiturage.covoiturage_api.repository.PassagerRepository;
import com.covoiturage.covoiturage_api.repository.UtilisateurRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private ConducteurRepository conducteurRepository;

    @Mock
    private PassagerRepository passagerRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    @DisplayName("Inscription Conducteur : doit hacher le mot de passe et forcer le rôle CONDUCTEUR")
    void registerConducteur_Success_HacheMotDePasseEtForceRole() {
        // Arrange
        RegisterConducteurRequest request = new RegisterConducteurRequest();
        request.setNom("El Rhilani");
        request.setPrenom("Rachad");
        request.setEmail("rachad@covoiturage.ma");
        request.setMotDePasse("password123");
        request.setTelephone("0661000001");
        request.setNumeroPermis("MA-55443");

        when(utilisateurRepository.existsByEmail(request.getEmail())).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("$2a$10$encodedBCryptHash");
        when(utilisateurRepository.save(any(Utilisateur.class))).thenAnswer(invocation -> {
            Utilisateur u = invocation.getArgument(0);
            u.setId(1L);
            u.getConducteur().setId(10L);
            return u;
        });

        // Act
        AuthResponse response = authService.registerConducteur(request);

        // Assert
        ArgumentCaptor<Utilisateur> userCaptor = ArgumentCaptor.forClass(Utilisateur.class);
        verify(utilisateurRepository).save(userCaptor.capture());
        Utilisateur savedUser = userCaptor.getValue();

        assertEquals("$2a$10$encodedBCryptHash", savedUser.getMotDePasse());
        assertNotEquals("password123", savedUser.getMotDePasse());
        assertEquals(RoleUtilisateur.CONDUCTEUR, savedUser.getRole());

        assertNotNull(response);
        assertEquals(1L, response.getUtilisateurId());
        assertEquals(10L, response.getProfilId());
        assertEquals("rachad@covoiturage.ma", response.getEmail());
        assertEquals(RoleUtilisateur.CONDUCTEUR, response.getRole());
        verify(passwordEncoder, times(1)).encode("password123");
    }

    @Test
    @DisplayName("Inscription Passager : doit hacher le mot de passe et forcer le rôle PASSAGER")
    void registerPassager_Success_HacheMotDePasseEtForceRole() {
        // Arrange
        RegisterPassagerRequest request = new RegisterPassagerRequest();
        request.setNom("Benali");
        request.setPrenom("Yasmine");
        request.setEmail("yasmine@covoiturage.ma");
        request.setMotDePasse("secretPass99");
        request.setTelephone("0662000002");

        when(utilisateurRepository.existsByEmail(request.getEmail())).thenReturn(false);
        when(passwordEncoder.encode("secretPass99")).thenReturn("$2a$10$passagerHash");
        when(utilisateurRepository.save(any(Utilisateur.class))).thenAnswer(invocation -> {
            Utilisateur u = invocation.getArgument(0);
            u.setId(2L);
            u.getPassager().setId(20L);
            return u;
        });

        // Act
        AuthResponse response = authService.registerPassager(request);

        // Assert
        ArgumentCaptor<Utilisateur> userCaptor = ArgumentCaptor.forClass(Utilisateur.class);
        verify(utilisateurRepository).save(userCaptor.capture());
        Utilisateur savedUser = userCaptor.getValue();

        assertEquals("$2a$10$passagerHash", savedUser.getMotDePasse());
        assertEquals(RoleUtilisateur.PASSAGER, savedUser.getRole());
        assertEquals(RoleUtilisateur.PASSAGER, response.getRole());
    }

    @Test
    @DisplayName("Inscription Conducteur : doit lever une exception si l'email est déjà utilisé")
    void registerConducteur_EmailDejaUtilise_ThrowsException() {
        // Arrange
        RegisterConducteurRequest request = new RegisterConducteurRequest();
        request.setEmail("existant@covoiturage.ma");
        request.setMotDePasse("password123");

        when(utilisateurRepository.existsByEmail("existant@covoiturage.ma")).thenReturn(true);

        // Act & Assert
        assertThrows(BusinessRuleException.class, () -> authService.registerConducteur(request));
        verify(passwordEncoder, never()).encode(any());
        verify(utilisateurRepository, never()).save(any());
    }

    @Test
    @DisplayName("Inscription Passager : doit lever une exception si l'email est déjà utilisé")
    void registerPassager_EmailDejaUtilise_ThrowsException() {
        // Arrange
        RegisterPassagerRequest request = new RegisterPassagerRequest();
        request.setEmail("existant@covoiturage.ma");
        request.setMotDePasse("password123");

        when(utilisateurRepository.existsByEmail("existant@covoiturage.ma")).thenReturn(true);

        // Act & Assert
        assertThrows(BusinessRuleException.class, () -> authService.registerPassager(request));
        verify(passwordEncoder, never()).encode(any());
        verify(utilisateurRepository, never()).save(any());
    }
}