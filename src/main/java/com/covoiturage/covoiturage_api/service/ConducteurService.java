package com.covoiturage.covoiturage_api.service;

import com.covoiturage.covoiturage_api.dto.request.ConducteurRequest;
import com.covoiturage.covoiturage_api.dto.response.ConducteurResponse;
import com.covoiturage.covoiturage_api.entity.Utilisateur;

import java.util.List;

public interface ConducteurService {

    ConducteurResponse creerConducteur(Utilisateur utilisateur, ConducteurRequest request);

    List<ConducteurResponse> listerConducteurs();

    ConducteurResponse consulterConducteur(Long id);

    ConducteurResponse modifierConducteur(Utilisateur utilisateur, ConducteurRequest request);

    List<ConducteurResponse> rechercherConducteurs(String query);
}