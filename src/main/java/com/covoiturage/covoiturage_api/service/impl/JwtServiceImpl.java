package com.covoiturage.covoiturage_api.service.impl;

import com.covoiturage.covoiturage_api.config.JwtProperties;
import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.service.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtServiceImpl implements JwtService {
    private final JwtProperties properties;
    private final SecretKey key;

    public JwtServiceImpl(JwtProperties properties) {
        this.properties = properties;
        byte[] bytes;
        try { bytes = Decoders.BASE64.decode(properties.secret()); }
        catch (RuntimeException ignored) { bytes = properties.secret().getBytes(java.nio.charset.StandardCharsets.UTF_8); }
        if (bytes.length < 32) throw new IllegalArgumentException("app.jwt.secret doit contenir au moins 256 bits");
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    @Override
    public String generateAccessToken(Utilisateur utilisateur) {
        Instant now = Instant.now();
        return Jwts.builder().subject(utilisateur.getEmail()).claim("role", utilisateur.getRole().name())
                .issuedAt(Date.from(now)).expiration(Date.from(now.plus(properties.accessTokenDuration())))
                .signWith(key).compact();
    }

    @Override
    public String extractSubject(String token) { return claims(token).getSubject(); }

    @Override
    public boolean isValid(String token) {
        try { claims(token); return true; }
        catch (RuntimeException ex) { return false; }
    }

    private Claims claims(String token) { return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload(); }

    @Override
    public long getAccessTokenDurationSeconds() { return properties.accessTokenDuration().toSeconds(); }
}
