package com.covoiturage.covoiturage_api.dto.auth;

import com.covoiturage.covoiturage_api.enums.RoleUtilisateur;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AuthResponse {
    private Long utilisateurId;
    private Long profilId;
    private String nom;
    private String prenom;
    private String email;
    private RoleUtilisateur role;
}