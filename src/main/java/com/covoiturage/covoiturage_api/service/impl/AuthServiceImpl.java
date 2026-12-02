package com.covoiturage.covoiturage_api.service.impl;

import com.covoiturage.covoiturage_api.dto.auth.*;
import com.covoiturage.covoiturage_api.entity.*;
import com.covoiturage.covoiturage_api.enums.RoleUtilisateur;
import com.covoiturage.covoiturage_api.exception.BusinessRuleException; // Mappée en 409 CONFLICT
import com.covoiturage.covoiturage_api.repository.*;
import com.covoiturage.covoiturage_api.service.AuthService;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UtilisateurRepository utilisateurRepository;
    private final ConducteurRepository conducteurRepository;
    private final PassagerRepository passagerRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public AuthResponse registerConducteur(RegisterConducteurRequest request) {
        if (utilisateurRepository.existsByEmail(request.getEmail())) {
            throw new BusinessRuleException("Un compte existe déjà avec cet email : " + request.getEmail());
        }

        Utilisateur utilisateur = Utilisateur.builder()
                .email(request.getEmail())
                .motDePasse(passwordEncoder.encode(request.getMotDePasse()))
                .role(RoleUtilisateur.CONDUCTEUR)
                .build();

        Conducteur conducteur = Conducteur.builder()
                .nom(request.getNom())
                .prenom(request.getPrenom())
                .email(request.getEmail())
                .telephone(request.getTelephone())
                .numeroPermis(request.getNumeroPermis())
                .utilisateur(utilisateur)
                .build();

        utilisateur.setConducteur(conducteur);
        Utilisateur savedUser = utilisateurRepository.save(utilisateur);

        return AuthResponse.builder()
                .utilisateurId(savedUser.getId())
                .profilId(savedUser.getConducteur().getId())
                .nom(conducteur.getNom())
                .prenom(conducteur.getPrenom())
                .email(savedUser.getEmail())
                .role(savedUser.getRole())
                .build();
    }

    @Override
    @Transactional
    public AuthResponse registerPassager(RegisterPassagerRequest request) {
        if (utilisateurRepository.existsByEmail(request.getEmail())) {
            throw new BusinessRuleException("Un compte existe déjà avec cet email : " + request.getEmail());
        }

        Utilisateur utilisateur = Utilisateur.builder()
                .email(request.getEmail())
                .motDePasse(passwordEncoder.encode(request.getMotDePasse()))
                .role(RoleUtilisateur.PASSAGER)
                .build();

        Passager passager = Passager.builder()
                .nom(request.getNom())
                .prenom(request.getPrenom())
                .email(request.getEmail())
                .telephone(request.getTelephone())
                .utilisateur(utilisateur)
                .build();

        utilisateur.setPassager(passager);
        Utilisateur savedUser = utilisateurRepository.save(utilisateur);

        return AuthResponse.builder()
                .utilisateurId(savedUser.getId())
                .profilId(savedUser.getPassager().getId())
                .nom(passager.getNom())
                .prenom(passager.getPrenom())
                .email(savedUser.getEmail())
                .role(savedUser.getRole())
                .build();
    }
}