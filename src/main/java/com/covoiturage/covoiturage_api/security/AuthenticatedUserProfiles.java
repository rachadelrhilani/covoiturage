package com.covoiturage.covoiturage_api.security;

import com.covoiturage.covoiturage_api.entity.Conducteur;
import com.covoiturage.covoiturage_api.entity.Passager;
import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.enums.RoleUtilisateur;
import com.covoiturage.covoiturage_api.exception.AccessDeniedActionException;

public final class AuthenticatedUserProfiles {

    private AuthenticatedUserProfiles() {
    }

    public static Conducteur requireConducteur(Utilisateur utilisateur) {
        requireRole(utilisateur, RoleUtilisateur.CONDUCTEUR);
        if (utilisateur.getConducteur() == null) {
            throw new AccessDeniedActionException("Aucun profil conducteur n'est associé à ce compte.");
        }
        return utilisateur.getConducteur();
    }

    public static Passager requirePassager(Utilisateur utilisateur) {
        requireRole(utilisateur, RoleUtilisateur.PASSAGER);
        if (utilisateur.getPassager() == null) {
            throw new AccessDeniedActionException("Aucun profil passager n'est associé à ce compte.");
        }
        return utilisateur.getPassager();
    }

    public static void requireRole(Utilisateur utilisateur, RoleUtilisateur role) {
        if (utilisateur == null || utilisateur.getRole() != role) {
            throw new AccessDeniedActionException("Cette action est réservée aux "
                    + (role == RoleUtilisateur.CONDUCTEUR ? "conducteurs." : "passagers."));
        }
    }
}