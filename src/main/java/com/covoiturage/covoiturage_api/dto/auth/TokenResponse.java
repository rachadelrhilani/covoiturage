package com.covoiturage.covoiturage_api.dto.auth;

import com.covoiturage.covoiturage_api.enums.RoleUtilisateur;
import lombok.Builder;
import lombok.Data;

@Data @Builder
public class TokenResponse {
    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private long expiresIn;
    private Long utilisateurId;
    private String email;
    private RoleUtilisateur role;
}
