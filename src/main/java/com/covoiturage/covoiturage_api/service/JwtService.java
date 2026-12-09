package com.covoiturage.covoiturage_api.service;

import com.covoiturage.covoiturage_api.entity.Utilisateur;

public interface JwtService {
    String generateAccessToken(Utilisateur utilisateur);
    String extractSubject(String token);
    boolean isValid(String token);
    long getAccessTokenDurationSeconds();
}
