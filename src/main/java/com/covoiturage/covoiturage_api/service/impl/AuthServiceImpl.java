package com.covoiturage.covoiturage_api.service.impl;

import com.covoiturage.covoiturage_api.dto.auth.*;
import com.covoiturage.covoiturage_api.entity.*;
import com.covoiturage.covoiturage_api.enums.RoleUtilisateur;
import com.covoiturage.covoiturage_api.exception.BusinessRuleException; // Mappée en 409 CONFLICT
import com.covoiturage.covoiturage_api.repository.*;
import com.covoiturage.covoiturage_api.dto.auth.LoginRequest;
import com.covoiturage.covoiturage_api.dto.auth.RefreshRequest;
import com.covoiturage.covoiturage_api.dto.auth.TokenResponse;
import com.covoiturage.covoiturage_api.entity.RefreshToken;
import com.covoiturage.covoiturage_api.service.JwtService;
import com.covoiturage.covoiturage_api.service.AuthService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final UtilisateurRepository utilisateurRepository;
    private final ConducteurRepository conducteurRepository;
    private final PassagerRepository passagerRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final com.covoiturage.covoiturage_api.config.JwtProperties jwtProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    @Override
    @Transactional
    public TokenResponse login(LoginRequest request) {
        Utilisateur user = utilisateurRepository.findByEmail(request.getEmail())
                .filter(u -> passwordEncoder.matches(request.getMotDePasse(), u.getMotDePasse()) && u.isEnabled())
                .orElse(null);
        if (user == null) {
            log.warn("security_event=login_failure");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides");
        }
        logAuthenticationEvent("login_success", user);
        return issueTokens(user);
    }

    @Override
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public TokenResponse refresh(RefreshRequest request) {
        String hash = hashToken(request.getRefreshToken());
        RefreshToken old = refreshTokenRepository.findByTokenHash(hash)
                .filter(token -> !token.isRevoked() && token.getExpiresAt().isAfter(Instant.now()))
                .orElse(null);
        if (old == null) {
            log.warn("security_event=refresh_failure");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token invalide ou expiré");
        }
        old.setRevoked(true);
        refreshTokenRepository.save(old);
        if (!old.getUtilisateur().isEnabled()) {
            logAuthenticationEvent("refresh_rejected_disabled", old.getUtilisateur());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Compte désactivé");
        }
        logAuthenticationEvent("refresh_success", old.getUtilisateur());
        return issueTokens(old.getUtilisateur());
    }

    @Override
    @Transactional
    public void logout(RefreshRequest request) {
        refreshTokenRepository.findByTokenHash(hashToken(request.getRefreshToken()))
                .filter(token -> !token.isRevoked() && token.getExpiresAt().isAfter(Instant.now()))
                .ifPresentOrElse(token -> {
                    token.setRevoked(true);
                    refreshTokenRepository.save(token);
                    logAuthenticationEvent("logout_success", token.getUtilisateur());
                }, () -> log.warn("security_event=logout_ignored_invalid_refresh_token"));
    }

    private TokenResponse issueTokens(Utilisateur user) {
        byte[] random = new byte[32];
        secureRandom.nextBytes(random);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        refreshTokenRepository.save(RefreshToken.builder().tokenHash(hashToken(refresh)).utilisateur(user)
                .expiresAt(Instant.now().plus(jwtProperties.refreshTokenDuration())).revoked(false).build());
        return TokenResponse.builder().accessToken(jwtService.generateAccessToken(user)).refreshToken(refresh)
                .tokenType("Bearer").expiresIn(jwtService.getAccessTokenDurationSeconds()).utilisateurId(user.getId())
                .email(user.getEmail()).role(user.getRole()).build();
    }

    private void logAuthenticationEvent(String event, Utilisateur user) {
        String oldUserId = MDC.get("user_id");
        String oldRole = MDC.get("role");
        MDC.put("user_id", String.valueOf(user.getId()));
        MDC.put("role", user.getRole().name());
        try {
            log.info("security_event={}", event);
        } finally {
            restoreMdc("user_id", oldUserId);
            restoreMdc("role", oldRole);
        }
    }

    private void restoreMdc(String key, String previousValue) {
        if (previousValue == null) {
            MDC.remove(key);
        } else {
            MDC.put(key, previousValue);
        }
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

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
